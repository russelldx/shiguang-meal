package com.shiguang.service.impl;

import com.shiguang.agent.config.AiProperties;
import com.shiguang.agent.llm.AiClient;
import com.shiguang.agent.prompt.PromptCatalog;
import com.shiguang.agent.skill.SkillRegistry;
import com.shiguang.common.BizException;
import com.shiguang.common.CurrentUser;
import com.shiguang.domain.dto.HomeDtos;
import com.shiguang.domain.dto.RecommendDtos;
import com.shiguang.domain.entity.Food;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.entity.Merchant;
import com.shiguang.mapper.FoodMapper;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.mapper.MerchantMapper;
import com.shiguang.service.CatalogService;
import com.shiguang.service.rule.MealRuleEngine;
import com.shiguang.service.rule.MealTimeResolver;
import com.shiguang.service.RecommendService;
import com.shiguang.service.SettingService;
import com.shiguang.service.TasteAnalyst;
import com.shiguang.service.WeatherService;
import com.shiguang.service.recommend.FoodUsage;
import com.shiguang.service.recommend.RandomPickStrategy;
import com.shiguang.service.recommend.RecommendAnswer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 推荐引擎：随机、最近、AI 四类入口。
 *
 * <p>约束：推荐结果优先来自用户已记录的菜品或食品库；AI 只从候选集中挑选，
 * 服务端校验菜品 ID 并用数据库价格覆盖模型输出，避免模型编造价格与菜品。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendServiceImpl implements RecommendService {

    private final FoodMapper foodMapper;
    private final MerchantMapper merchantMapper;
    private final MealRecordMapper mealMapper;
    private final CatalogService catalogService;
    private final SettingService settingService;
    private final WeatherService weatherService;
    private final AiClient aiClient;
    private final SkillRegistry skillRegistry;
    private final MealRuleEngine ruleEngine;
    private final TasteAnalyst tasteAnalyst;
    private final MealTimeResolver mealTimeResolver;
    private final AiProperties aiProperties;
    private final PromptCatalog promptCatalog;
    private final RandomPickStrategy randomPickStrategy;

    @Override
    public RecommendDtos.RandomVo random(Integer mealType) {
        long userId = CurrentUser.id();
        List<Food> pool = pool(userId, mealType);
        if (pool.isEmpty()) {
            return new RecommendDtos.RandomVo(null, List.of(),
                    "这个餐次还没有可选的菜品，先去食品库添加吧");
        }
        Map<Long, FoodUsage> usage = usageMap(userId, mealType);
        List<Food> picked = randomPickStrategy.pick(pool, usage, LocalDateTime.now(), 3);
        Food pick = picked.get(0);
        List<RecommendDtos.FoodCard> alternatives = picked.stream().skip(1)
                .map(f -> cardOf(f, lastOf(usage, f.getId()), "备选"))
                .toList();
        return new RecommendDtos.RandomVo(cardOf(pick, lastOf(usage, pick.getId()), null),
                alternatives, "优先挑你常吃的，刚吃过的往后放，不合适再换一个");
    }

    @Override
    public RecommendDtos.RecentVo recent(Integer mealType) {
        long userId = CurrentUser.id();
        List<MealRecord> records = mealMapper.selectRecentByMealType(userId, mealType, 30);
        if (records.isEmpty()) {
            return new RecommendDtos.RecentVo(List.of(), "这个餐次还没有记录");
        }
        Map<String, List<MealRecord>> grouped = records.stream()
                .collect(Collectors.groupingBy(MealRecord::getFoodName,
                        LinkedHashMap::new, Collectors.toList()));
        List<RecommendDtos.FoodCard> cards = grouped.entrySet().stream()
                .limit(6)
                .map(e -> {
                    MealRecord latest = e.getValue().get(0);
                    String reason = e.getValue().size() > 1
                            ? "最近吃过 " + e.getValue().size() + " 次" : "最近吃过";
                    int days = (int) ChronoUnit.DAYS.between(latest.getEatenAt().toLocalDate(),
                            LocalDate.now());
                    return new RecommendDtos.FoodCard(latest.getFoodId(), latest.getFoodName(),
                            latest.getMerchantName(), latest.getFoodKind(), latest.getAmount(),
                            reason, days);
                })
                .toList();
        String summary = "最近 " + records.size() + " 条记录，出现最多的是 "
                + grouped.keySet().stream().limit(2).collect(Collectors.joining("、"));
        return new RecommendDtos.RecentVo(cards, summary);
    }

    /**
     * 普通 AI 推荐：先跑一轮固定规则，再把规则、天气与候选集交给模型。
     *
     * <p>规则顺序为节日 → 天气 → 餐次 → 用户原话 → 预算 → 最近重复 → 周末。
     * 命中项写进提示词，模型只能在规则与候选集内挑选；模型失败时直接按规则分数出结果。</p>
     */
    @Override
    public RecommendDtos.AiRecommendVo aiRecommend(RecommendDtos.AiRecommendReq req) {
        long userId = CurrentUser.id();
        int mealType = req.getMealType() == null ? currentMealType() : req.getMealType();
        List<Food> pool = pool(userId, mealType);
        if (pool.isEmpty()) {
            throw new BizException("这个餐次还没有可选的菜品，先去食品库添加");
        }
        Map<Long, LocalDateTime> lastEaten = lastEatenMap(userId, mealType);
        RecommendDtos.TasteProfileVo profile = tasteAnalyst.profile(userId);

        var setting = settingService.load(userId);
        HomeDtos.WeatherVo weather = weatherService.weather(setting.getProvince(), setting.getCity());

        List<Food> usable = affordable(pool, req.getBudget());
        MealRuleEngine.Verdict verdict = ruleEngine.evaluate(LocalDateTime.now(), mealType,
                weather, req.getMood(), req.getBudget(), lastEaten, usable);

        if (!aiClient.available()) {
            return ruleResult(verdict, lastEaten, "智能推荐暂不可用，先按今天的规则挑。");
        }

        int max = aiProperties.getMaxCandidates();
        List<Food> candidates = verdict.getRanked().stream().limit(max).toList();
        Map<Long, Food> byId = new HashMap<>();
        candidates.forEach(f -> byId.put(f.getId(), f));

        String system = promptCatalog.get("recommend-system") + "\n\n" + skillRegistry.compose();
        LocalDate today = LocalDate.now();
        Map<String, String> variables = new HashMap<>();
        variables.put("date", today.toString());
        variables.put("weekday", weekday(today));
        variables.put("meal", RecommendService.mealTypeName(mealType));
        String weatherText = weatherService.summaryOrNull(weather);
        variables.put("weatherLine", weatherText == null ? "" : "天气：" + weatherText + "\n");
        variables.put("moodLine", StringUtils.hasText(req.getMood())
                ? "用户想法：" + req.getMood() + "\n" : "");
        variables.put("budgetLine", req.getBudget() == null ? ""
                : "预算：约 " + req.getBudget().stripTrailingZeros().toPlainString() + " 元\n");
        variables.put("recent", recentBrief(userId, mealType));
        variables.put("taste", profile.getSummary() == null ? "" : profile.getSummary());
        variables.put("rules", verdict.getHits().isEmpty()
                ? "没有特殊规则，按口味画像与最近记录挑。"
                : String.join("\n", verdict.promptLines()));
        variables.put("candidates", candidateLines(candidates, verdict));
        String user = promptCatalog.render("recommend-user", variables);

        try {
            RecommendAnswer answer = aiClient.askEntity(userId, system, user, RecommendAnswer.class);
            List<RecommendDtos.FoodCard> cards = new ArrayList<>();
            Set<Long> used = new LinkedHashSet<>();
            List<RecommendAnswer.Pick> picks = answer.getPicks() == null ? List.of() : answer.getPicks();
            for (RecommendAnswer.Pick pick : picks) {
                long id = pick.getFoodId() == null ? 0 : pick.getFoodId();
                Food food = byId.get(id);
                if (food == null || !used.add(id)) {
                    continue;
                }
                String reason = pick.getReason() == null ? "" : pick.getReason();
                cards.add(cardOf(food, lastEaten.get(id), reason));
                if (cards.size() >= 3) {
                    break;
                }
            }
            if (cards.isEmpty()) {
                throw new IllegalStateException("模型未返回有效菜品");
            }
            cards = withFestivalFirst(verdict, cards, lastEaten);
            String summary = StringUtils.hasText(answer.getSummary())
                    ? answer.getSummary() : "按你的口味挑了这几个";
            if (verdict.getFestivalPick() != null && verdict.getFestivalName() != null
                    && !summary.contains(verdict.getFestivalName())) {
                summary = "今天是" + verdict.getFestivalName() + "，" + summary;
            }
            return new RecommendDtos.AiRecommendVo(cards, summary, "DEEPSEEK", false,
                    LocalDateTime.now(), verdict.chips());
        } catch (BizException e) {
            if (e.getCode() == 429) {
                throw e;
            }
            log.warn("AI 推荐失败，降级为规则: {}", e.getMessage());
            return ruleResult(verdict, lastEaten, "智能推荐暂时走不通，先按今天的规则挑。");
        } catch (Exception e) {
            log.warn("AI 推荐解析失败，降级为规则: {}", e.getMessage());
            return ruleResult(verdict, lastEaten, "智能推荐暂时走不通，先按今天的规则挑。");
        }
    }

    @Override
    public RecommendDtos.FoodCard cardOf(Food food, LocalDateTime last, String reason) {
        String merchantName = merchantNames(List.of(food)).get(food.getMerchantId());
        Integer days = last == null ? null
                : (int) Math.max(0, Duration.between(last, LocalDateTime.now()).toDays());
        String text = reason;
        if (!StringUtils.hasText(text)) {
            if (days == null) {
                text = "还没记录过，正好尝个鲜";
            } else if (days == 0) {
                text = "今天吃过了，还想再来一次";
            } else if (days <= 3) {
                text = days + " 天前吃过，熟悉的味道";
            } else {
                text = "已经 " + days + " 天没吃了";
            }
        }
        return new RecommendDtos.FoodCard(food.getId(), food.getName(), merchantName,
                food.getKind(), food.getBasePrice(), text, days);
    }

    @Override
    public int currentMealType() {
        return mealTimeResolver.current(CurrentUser.id());
    }

    /** 供聊天工具查询：某个餐次下当前用户可选的菜品。 */
    @Override
    public List<RecommendDtos.FoodCard> menu(int mealType, int limit) {
        long userId = CurrentUser.id();
        List<Food> pool = pool(userId, mealType);
        Map<Long, LocalDateTime> lastEaten = lastEatenMap(userId, mealType);
        return pool.stream()
                .limit(Math.max(1, Math.min(limit, 30)))
                .map(food -> cardOf(food, lastEaten.get(food.getId()), null))
                .toList();
    }

    // ---------- 内部 ----------

    /** 不开模型或模型失败时的规则结果：按命中规则排序，取前三。 */
    private RecommendDtos.AiRecommendVo ruleResult(MealRuleEngine.Verdict verdict,
                                                   Map<Long, LocalDateTime> lastEaten,
                                                   String note) {
        List<RecommendDtos.FoodCard> cards = verdict.getRanked().stream()
                .limit(3)
                .map(food -> cardOf(food, lastEaten.get(food.getId()), reasonOf(verdict, food)))
                .toList();
        StringBuilder summary = new StringBuilder(note);
        if (!verdict.getHits().isEmpty()) {
            summary.append("命中 ").append(String.join("、", verdict.chips())).append("。");
        }
        if (verdict.getFestivalName() != null && verdict.getFestivalPick() == null) {
            summary.append("今天是").append(verdict.getFestivalName())
                    .append("，菜单里还没有应景的，回头可以去食品库添一道。");
        }
        return new RecommendDtos.AiRecommendVo(cards, summary.toString(), "RULE", true,
                LocalDateTime.now(), verdict.chips());
    }

    /** 节日有应景菜时放在第一位，保证固定规则不被模型忽略。 */
    private List<RecommendDtos.FoodCard> withFestivalFirst(MealRuleEngine.Verdict verdict,
                                                           List<RecommendDtos.FoodCard> cards,
                                                           Map<Long, LocalDateTime> lastEaten) {
        Food festival = verdict.getFestivalPick();
        if (festival == null || cards.stream().anyMatch(c -> festival.getId().equals(c.getFoodId()))) {
            return cards;
        }
        List<RecommendDtos.FoodCard> result = new ArrayList<>();
        result.add(cardOf(festival, lastEaten.get(festival.getId()),
                "今天是" + verdict.getFestivalName() + "，先应个景"));
        for (RecommendDtos.FoodCard card : cards) {
            if (result.size() >= 3) {
                break;
            }
            if (!festival.getId().equals(card.getFoodId())) {
                result.add(card);
            }
        }
        return result;
    }

    private String reasonOf(MealRuleEngine.Verdict verdict, Food food) {
        List<String> names = verdict.getMatchedRules().get(food.getId());
        return names == null || names.isEmpty() ? null : "命中：" + String.join("、", names);
    }

    /** 预算硬约束：够挑三家才过滤，否则保留全部候选、只降权。 */
    private List<Food> affordable(List<Food> pool, BigDecimal budget) {
        if (budget == null || budget.signum() <= 0) {
            return pool;
        }
        List<Food> within = pool.stream()
                .filter(food -> food.getBasePrice() != null
                        && food.getBasePrice().compareTo(budget) <= 0)
                .toList();
        return within.size() >= 3 ? within : pool;
    }

    private String weekday(LocalDate date) {
        return switch (date.getDayOfWeek()) {
            case MONDAY -> "周一";
            case TUESDAY -> "周二";
            case WEDNESDAY -> "周三";
            case THURSDAY -> "周四";
            case FRIDAY -> "周五";
            case SATURDAY -> "周六";
            case SUNDAY -> "周日";
        };
    }

    /** 推荐候选只取食品库 sg_food 里启用且对本用户可见的菜品，不吃记录里的自由文本。 */
    private List<Food> pool(long userId, int mealType) {
        return catalogService.allVisibleFoods(userId).stream()
                .filter(f -> f.getMealTypes() != null
                        && List.of(f.getMealTypes().split(",")).contains(String.valueOf(mealType)))
                .toList();
    }

    private Map<Long, LocalDateTime> lastEatenMap(long userId, int mealType) {
        Map<Long, LocalDateTime> result = new HashMap<>();
        for (MealRecord record : mealMapper.selectRecentByMealType(userId, mealType, 60)) {
            if (record.getFoodId() != null) {
                result.merge(record.getFoodId(), record.getEatenAt(),
                        (a, b) -> a.isAfter(b) ? a : b);
            }
        }
        return result;
    }

    private String recentBrief(long userId, int mealType) {
        List<MealRecord> records = mealMapper.selectRecentByMealType(userId, mealType, 5);
        if (records.isEmpty()) {
            return "暂无记录";
        }
        return records.stream()
                .map(r -> r.getFoodName() + "（" + r.getEatenAt().toLocalDate() + "）")
                .collect(Collectors.joining("，"));
    }

    /** 候选菜品清单：一行一道菜，字段顺序与 recommend-user 模板一致。 */
    private String candidateLines(List<Food> candidates, MealRuleEngine.Verdict verdict) {
        Map<Long, String> names = merchantNames(candidates);
        StringBuilder text = new StringBuilder();
        for (Food food : candidates) {
            text.append(food.getId()).append(" | ").append(food.getName()).append(" | ")
                    .append(names.getOrDefault(food.getMerchantId(), "")).append(" | ")
                    .append(food.getBasePrice()).append(" | ")
                    .append("COMBO".equals(food.getKind()) ? "套餐" : "单品").append(" | ")
                    .append(food.getTags() == null ? "" : food.getTags()).append(" | ")
                    .append(String.join("、", verdict.getMatchedRules().getOrDefault(food.getId(), List.of())))
                    .append('\n');
        }
        return text.toString();
    }

    private Map<Long, String> merchantNames(List<Food> foods) {
        List<Long> ids = foods.stream().map(Food::getMerchantId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return merchantMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName));
    }

    /**
     * 随机推荐的使用统计：同一餐次最近 500 条记录，算每道菜的次数与最后一次时间。
     *
     * <p>次数代表口味偏好，最后一次时间用来避开刚吃过的菜。</p>
     */
    private Map<Long, FoodUsage> usageMap(long userId, int mealType) {
        Map<Long, FoodUsage> result = new HashMap<>();
        for (MealRecord record : mealMapper.selectRecentByMealType(userId, mealType, 500)) {
            if (record.getFoodId() == null) {
                continue;
            }
            result.merge(record.getFoodId(), new FoodUsage(record.getEatenAt(), 1),
                    FoodUsage::plus);
        }
        return result;
    }

    /** 取某道菜的最后一次时间，没吃过返回 null。 */
    private static LocalDateTime lastOf(Map<Long, FoodUsage> usage, Long foodId) {
        return usage.getOrDefault(foodId, FoodUsage.NONE).getLast();
    }

    /** 供首页与聊天复用：简单价格描述。 */
    @Override
    public String priceText(BigDecimal price) {
        return price == null ? "价格待定" : price.setScale(2, java.math.RoundingMode.HALF_UP) + " 元";
    }
}
