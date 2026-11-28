package com.shiguang.service.rule;

import com.shiguang.domain.entity.Food;
import com.shiguang.domain.dto.HomeDtos;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 推荐规则轮训：每次推荐先把一组固定规则按顺序过一遍，再交给模型判断。
 *
 * <p>规则来源是“日期 / 天气 / 餐次 / 用户原话 / 预算 / 最近记录”，顺序即优先级。
 * 命中结果一方面拼进系统提示词，要求模型服从；另一方面换算成候选菜品分数，
 * 用来排序候选、在模型不可用时直接给出规则推荐。模型只负责在规则框架内挑菜与措辞，
 * 不能越过候选集编造菜品或价格。</p>
 */
@Service
public class MealRuleEngine {

    /** 一条命中的规则：既给模型看，也参与候选打分。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Hit {

        private String code;
        private String name;
        private String evidence;
        private String advice;
        private int weight;
        private List<String> match;
        private List<String> avoid;
        private BigDecimal priceCap;

        public Hit(String code, String name, String evidence, String advice,
                   int weight, List<String> match, List<String> avoid) {
            this(code, name, evidence, advice, weight, match, avoid, null);
        }

        public String promptLine() {
            String head = "【" + name + "】" + evidence;
            return StringUtils.hasText(advice) ? head + "。要求：" + advice : head;
        }
    }

    /** 一轮判定的结果：命中规则、候选排序、每条菜命中了什么。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Verdict {

        private LocalDate date;
        private int mealType;
        private List<Hit> hits;
        private List<Food> ranked;
        private Map<Long, Integer> scores;
        private Map<Long, List<String>> matchedRules;
        private Food topPick;
        private Food festivalPick;
        private String festivalName;

        public List<String> chips() {
            return hits.stream().map(Hit::getName).toList();
        }

        public List<String> promptLines() {
            return hits.stream().map(Hit::promptLine).toList();
        }
    }

    @Getter
    @AllArgsConstructor
    private static class Festival {

        private final String name;
        private final List<String> foods;
        private final String advice;
    }

    /**
     * 农历节日按公历日期列出；表里没有的年份不猜，宁可少一条规则。
     * 冬至是节气，直接按公历日期记。
     */
    private static final Map<LocalDate, Festival> FESTIVALS = Map.ofEntries(
            Map.entry(LocalDate.of(2026, 1, 1), new Festival("元旦",
                    List.of(), "新年的第一顿，挑顺口的")),
            Map.entry(LocalDate.of(2026, 2, 17), new Festival("春节",
                    List.of("饺子"), "吃饺子，或者一顿像样的家常年饭")),
            Map.entry(LocalDate.of(2026, 3, 3), new Festival("元宵节",
                    List.of("汤圆"), "来碗汤圆应景")),
            Map.entry(LocalDate.of(2026, 6, 19), new Festival("端午节",
                    List.of("粽子"), "有粽子就吃粽子，没有就选一顿顺口的")),
            Map.entry(LocalDate.of(2026, 9, 25), new Festival("中秋节",
                    List.of("月饼"), "有月饼就吃月饼，没有就选一顿像样的团圆餐")),
            Map.entry(LocalDate.of(2026, 10, 18), new Festival("重阳节",
                    List.of("糕"), "重阳糕应景，没有就清淡一顿")),
            Map.entry(LocalDate.of(2026, 12, 22), new Festival("冬至",
                    List.of("饺子", "汤圆"), "北方饺子、南方汤圆，吃口热的")),
            Map.entry(LocalDate.of(2027, 1, 1), new Festival("元旦",
                    List.of(), "新年的第一顿，挑顺口的")),
            Map.entry(LocalDate.of(2027, 1, 15), new Festival("腊八",
                    List.of("粥"), "来碗腊八粥，暖胃")),
            Map.entry(LocalDate.of(2027, 2, 6), new Festival("春节",
                    List.of("饺子"), "吃饺子，或者一顿像样的家常年饭")),
            Map.entry(LocalDate.of(2027, 2, 20), new Festival("元宵节",
                    List.of("汤圆"), "来碗汤圆应景")),
            Map.entry(LocalDate.of(2027, 6, 9), new Festival("端午节",
                    List.of("粽子"), "有粽子就吃粽子，没有就选一顿顺口的")),
            Map.entry(LocalDate.of(2027, 9, 15), new Festival("中秋节",
                    List.of("月饼"), "有月饼就吃月饼，没有就选一顿像样的团圆餐")),
            Map.entry(LocalDate.of(2027, 10, 8), new Festival("重阳节",
                    List.of("糕"), "重阳糕应景，没有就清淡一顿")),
            Map.entry(LocalDate.of(2027, 12, 22), new Festival("冬至",
                    List.of("饺子", "汤圆"), "北方饺子、南方汤圆，吃口热的"))
    );

    /**
     * 跑一轮规则。
     *
     * @param now       当前时间，用于节日与“多久没吃”的判断
     * @param mealType  当前餐次：1 早餐、2 午餐、3 晚餐、4 加餐
     * @param weather   天气，可为空（用户关掉了天气或抓取失败）
     * @param mood      用户原话，可为空
     * @param budget    预算，可为空
     * @param lastEaten 菜品最近一次被吃的时间
     * @param pool      本次可选的候选菜品
     */
    public Verdict evaluate(LocalDateTime now, int mealType, HomeDtos.WeatherVo weather,
                            String mood, BigDecimal budget,
                            Map<Long, LocalDateTime> lastEaten, List<Food> pool) {
        LocalDate date = now.toLocalDate();
        List<Hit> hits = new ArrayList<>();

        Festival festival = FESTIVALS.get(date);
        if (festival != null) {
            hits.add(new Hit("FESTIVAL", festival.getName(), "今天是" + festival.getName(),
                    festival.getAdvice(), 8, festival.getFoods(), List.of()));
        }
        weatherHit(weather).ifPresent(hits::add);
        Hit meal = mealHit(mealType);
        if (meal != null) {
            hits.add(meal);
        }
        hits.addAll(moodHits(mood));
        if (budget != null && budget.signum() > 0) {
            String value = plain(budget);
            hits.add(new Hit("BUDGET", "预算 " + value + " 元",
                    "用户预算约 " + value + " 元", "只推荐不超过预算的", 4,
                    List.of(), List.of(), budget));
        }
        recentHit(now, lastEaten, pool).ifPresent(hits::add);
        weekendHit(date).ifPresent(hits::add);

        Map<Long, Integer> scores = new HashMap<>();
        Map<Long, List<String>> matched = new HashMap<>();
        for (Food food : pool) {
            int score = 0;
            List<String> names = new ArrayList<>();
            for (Hit hit : hits) {
                if (containsAny(food, hit.getMatch())) {
                    score += hit.getWeight();
                    names.add(hit.getName());
                }
                if (containsAny(food, hit.getAvoid())) {
                    score -= Math.max(2, hit.getWeight() - 1);
                }
                if (hit.getPriceCap() != null && food.getBasePrice() != null) {
                    boolean within = food.getBasePrice().compareTo(hit.getPriceCap()) <= 0;
                    score += within ? hit.getWeight() : -12;
                }
            }
            LocalDateTime last = lastEaten.get(food.getId());
            if (last != null) {
                long days = Duration.between(last, now).toDays();
                if (days <= 2) {
                    score -= 3;
                } else if (days >= 14) {
                    score += 2;
                }
            }
            scores.put(food.getId(), score);
            if (!names.isEmpty()) {
                matched.put(food.getId(), List.copyOf(names));
            }
        }

        List<Food> ranked = new ArrayList<>(pool);
        ranked.sort(Comparator
                .comparingInt((Food food) -> scores.getOrDefault(food.getId(), 0)).reversed()
                .thenComparing(food -> lastEaten.getOrDefault(food.getId(), LocalDateTime.MIN))
                .thenComparing(Food::getId));

        Food topPick = ranked.isEmpty() ? null : ranked.get(0);
        Food festivalPick = festival == null ? null : pool.stream()
                .filter(food -> containsAny(food, festival.getFoods()))
                .max(Comparator.comparingInt(food -> scores.getOrDefault(food.getId(), 0)))
                .orElse(null);
        String festivalName = festival == null ? null : festival.getName();

        return new Verdict(date, mealType, List.copyOf(hits), List.copyOf(ranked),
                Map.copyOf(scores), Map.copyOf(matched), topPick, festivalPick, festivalName);
    }

    // ---------- 各类规则 ----------

    private Optional<Hit> weatherHit(HomeDtos.WeatherVo weather) {
        if (weather == null || !StringUtils.hasText(weather.getText())) {
            return Optional.empty();
        }
        String text = weather.getText();
        double temperature = parse(weather.getTemperature(), parse(weather.getFeelsLike(), 20));
        String evidence = weather.getCity() + " " + text + " " + temperatureText(weather) + "℃";
        boolean wet = text.contains("雨") || text.contains("雪") || text.contains("雷");
        if (wet || temperature <= 10) {
            return Optional.of(new Hit("WEATHER_COLD", wet ? "雨雪暖胃" : "降温暖胃",
                    evidence, "优先汤面、砂锅、粥、汤食；避开冰凉生冷", 5,
                    List.of("汤", "面", "粉", "粥", "锅", "抄手", "馄饨", "暖胃", "热"),
                    List.of("冰", "冷", "凉", "沙拉", "甜品")));
        }
        if (temperature >= 30 || (text.contains("晴") && temperature >= 28)) {
            return Optional.of(new Hit("WEATHER_HOT", "天热清爽",
                    evidence, "优先清爽、开胃、凉一点的，避开重油重辣", 5,
                    List.of("凉", "冷", "沙拉", "轻食", "酸奶", "水果", "冰"),
                    List.of("火锅", "砂锅", "香锅", "烧烤")));
        }
        return Optional.empty();
    }

    private Hit mealHit(int mealType) {
        return switch (mealType) {
            case 1 -> new Hit("MEAL_BREAKFAST", "早餐", "这一餐是早餐",
                    "优先包子、粥、豆浆、蛋、面食，别太油", 4,
                    List.of("早餐", "包子", "粥", "豆浆", "油条", "蒸饺", "三明治",
                            "饭团", "蛋", "面", "抄手"),
                    List.of("烧烤", "火锅", "香锅", "重口"));
            case 3 -> new Hit("MEAL_DINNER", "晚餐清淡", "这一餐是晚餐",
                    "偏清淡少油，分量别太撑", 2,
                    List.of("清淡", "素食", "蔬菜", "汤", "粥", "轻食", "蒸"),
                    List.of());
            case 4 -> new Hit("MEAL_SNACK", "加餐轻量", "这一餐是加餐",
                    "选小份、轻量的，别顶掉正餐", 3,
                    List.of("酸奶", "水果", "甜品", "小吃", "关东煮", "煎蛋", "饭团", "烤"),
                    List.of("盖饭", "套餐"));
            default -> null;
        };
    }

    private List<Hit> moodHits(String mood) {
        if (!StringUtils.hasText(mood)) {
            return List.of();
        }
        String text = mood.trim();
        List<Hit> hits = new ArrayList<>();
        boolean refusesSpicy = hasAny(text, "不辣", "别辣", "不要辣");
        if (!refusesSpicy && hasAny(text, "辣", "重口", "川味", "香锅")) {
            hits.add(new Hit("MOOD_SPICY", "想吃辣", "用户说：" + text,
                    "优先辣味、川味、香锅、烧烤", 4,
                    List.of("辣", "川味", "香锅", "火锅", "烧烤", "重口", "泡椒"),
                    List.of("清淡")));
        }
        if (hasAny(text, "清淡", "不辣", "别辣", "少油", "减脂", "轻食", "健康", "素")) {
            hits.add(new Hit("MOOD_LIGHT", "想吃清淡", "用户说：" + text,
                    "优先清淡、少油、蒸煮、轻食", 4,
                    List.of("清淡", "轻食", "素食", "汤", "粥", "沙拉", "低卡", "蔬菜"),
                    List.of("辣", "重口", "烧烤", "香锅")));
        }
        if (hasAny(text, "热乎", "暖和", "暖胃", "热汤", "热的", "冷")) {
            hits.add(new Hit("MOOD_WARM", "想吃热乎", "用户说：" + text,
                    "优先汤面、砂锅、粥、热食", 4,
                    List.of("汤", "面", "粥", "锅", "暖胃", "热", "粉", "抄手"),
                    List.of("冰", "凉", "沙拉")));
        }
        if (hasAny(text, "便宜", "省钱", "实惠", "预算紧", "穷")) {
            hits.add(new Hit("MOOD_CHEAP", "想吃实惠", "用户说：" + text,
                    "优先十元上下的，别推荐贵的", 4,
                    List.of(), List.of(), new BigDecimal("10.00")));
        }
        if (hasAny(text, "赶时间", "快点", "方便", "带走", "简单")) {
            hits.add(new Hit("MOOD_FAST", "想快点吃", "用户说：" + text,
                    "优先便携、快餐、套餐类", 4,
                    List.of("便携", "快餐", "套餐", "盖饭", "饭团", "三明治", "关东煮"),
                    List.of()));
        }
        if (hasAny(text, "没胃口", "开胃", "不想吃", "腻")) {
            hits.add(new Hit("MOOD_APPETITE", "想开胃", "用户说：" + text,
                    "优先酸辣、汤水、凉菜这类开胃的", 4,
                    List.of("酸", "辣", "汤", "凉", "开胃", "泡椒"),
                    List.of()));
        }
        if (hasAny(text, "甜", "甜品")) {
            hits.add(new Hit("MOOD_SWEET", "想吃甜", "用户说：" + text,
                    "优先甜品、酸奶、水果", 4,
                    List.of("甜品", "酸奶", "水果", "蛋糕"),
                    List.of()));
        }
        return hits.stream().limit(3).toList();
    }

    private Optional<Hit> recentHit(LocalDateTime now, Map<Long, LocalDateTime> lastEaten,
                                    List<Food> pool) {
        List<String> recent = pool.stream()
                .filter(food -> {
                    LocalDateTime last = lastEaten.get(food.getId());
                    return last != null && Duration.between(last, now).toDays() <= 2;
                })
                .map(Food::getName)
                .distinct()
                .limit(4)
                .toList();
        if (recent.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Hit("RECENT", "避免重复",
                "近 3 天吃过：" + String.join("、", recent),
                "这一轮别把它们排前面，优先很久没吃或没吃过的", 0,
                List.of(), List.of()));
    }

    private Optional<Hit> weekendHit(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
            return Optional.empty();
        }
        return Optional.of(new Hit("WEEKEND", "周末改善", "今天是周末",
                "可以吃顿好的，烧烤、火锅、聚餐类都行", 2,
                List.of("烧烤", "火锅", "聚餐", "烤鱼", "套餐"),
                List.of()));
    }

    // ---------- 小工具 ----------

    private boolean containsAny(Food food, List<String> keywords) {
        if (keywords == null || keywords.isEmpty()) {
            return false;
        }
        String text = (food.getName() == null ? "" : food.getName())
                + "," + (food.getTags() == null ? "" : food.getTags())
                + "," + (food.getDescription() == null ? "" : food.getDescription());
        return keywords.stream().anyMatch(text::contains);
    }

    private boolean hasAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String temperatureText(HomeDtos.WeatherVo weather) {
        return StringUtils.hasText(weather.getTemperature()) ? weather.getTemperature() : "--";
    }

    private double parse(String value, double fallback) {
        if (!StringUtils.hasText(value)) {
            return fallback;
        }
        String cleaned = value.replaceAll("[^0-9.\\-]", "");
        if (cleaned.isEmpty()) {
            return fallback;
        }
        try {
            return Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
