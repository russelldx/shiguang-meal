package com.shiguang.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiguang.agent.guard.SensitiveWords;
import com.shiguang.common.BizException;
import com.shiguang.domain.dto.CatalogDtos;
import com.shiguang.domain.dto.RecommendDtos;
import com.shiguang.domain.dto.StatsDtos;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.service.AgentToolService;
import com.shiguang.agent.policy.AgentWritePermission;
import com.shiguang.service.CatalogService;
import com.shiguang.service.rule.MealTimeResolver;
import com.shiguang.service.RecommendService;
import com.shiguang.service.SettingService;
import com.shiguang.service.SqlQueryService;
import com.shiguang.service.TasteAnalyst;
import com.shiguang.service.WeatherService;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 聊天助手的工具实现：让模型按需查用户自己的记录，或在用户明确要求时写入商户/菜品。
 *
 * <p>查询类工具只读、只查当前用户；写入类工具也只能落在当前用户名下，参数先校验再落库。
 * 输出统一截断到 900 字，避免把整张表塞回提示词。工具声明在
 * {@code com.shiguang.agent.tool} 下，由 Spring AI 的 {@code @Tool} 暴露给模型；
 * 这里保留参数解析、权限判定与用户隔离的实现，未知工具或参数越界时返回可读提示，不抛异常。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentToolServiceImpl implements AgentToolService {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private static final int TOOL_CHARS = 900;
    private static final ObjectMapper JSON = new ObjectMapper();

    private final MealRecordMapper mealMapper;
    private final TasteAnalyst tasteAnalyst;
    private final SettingService settingService;
    private final WeatherService weatherService;
    private final MealTimeResolver mealTimeResolver;
    private final RecommendService recommendService;
    private final CatalogService catalogService;
    private final SqlQueryService sqlQueryService;
    private final SensitiveWords sensitiveWords;

    @Getter
    @AllArgsConstructor
    private static class MerchantPick {

        private final CatalogDtos.MerchantVo merchant;
        private final String problem;
    }

    @Getter
    @AllArgsConstructor
    private static class FoodPick {

        private final CatalogDtos.FoodVo food;
        private final String problem;
    }

    /** 工具声明在 agent.tool 包，这里按工具名分发；参数已由注解方法整理成 Map。 */
    @Override
    public String call(long userId, String tool, Map<String, Object> args, String userMessage) {
        JsonNode node = args == null || args.isEmpty()
                ? JSON.createObjectNode() : JSON.valueToTree(args);
        return call(userId, new Call(tool, node), userMessage);
    }

    @Override
    public String call(long userId, Call call, String userMessage) {
        if (hasSensitiveArg(call.getArgs())) {
            log.warn("agent 工具参数命中敏感词，已拒绝 user={} tool={}", userId, call.getTool());
            return "这次参数里带上了敏感信息，不能查询或写入。告诉用户换个说法，不要把原文重复出来。";
        }
        AgentWritePermission.Scope scope = AgentWritePermission.scopeOf(call.getTool());
        if (scope != null) {
            AgentWritePermission permission = AgentWritePermission.of(settingService.load(userId));
            if (!permission.allows(scope)) {
                log.warn("agent 写操作被权限拦截 user={} tool={} scope={}", userId, call.getTool(), scope);
                return permission.denial(scope);
            }
            if (!AgentToolService.hasWriteIntent(scope, userMessage)) {
                return "没有检测到" + switch (scope) {
                    case ADD -> "新增";
                    case UPDATE -> "修改";
                    case DELETE -> "删除";
                } + "请求。只有用户这句话明确要求时才能写库，先按已有信息回答。";
            }
        }
        try {
            return switch (call.getTool()) {
                case "recent_meals" -> recentMeals(userId, days(call, 7, 30), limit(call, 8, 20));
                case "meal_stats" -> mealStats(userId, days(call, 7, 90));
                case "taste_profile" -> tasteProfile(userId);
                case "today_meals" -> todayMeals(userId);
                case "weather" -> weather(userId);
                case "menu" -> menu(userId, mealType(userId, call));
                case "query_data" -> sqlQueryService.query(userId, rawArg(call, "sql"));
                case "add_merchant" -> addMerchant(userId, call);
                case "add_food" -> addFood(userId, call);
                case "update_merchant" -> updateMerchant(call);
                case "update_food" -> updateFood(userId, call);
                case "delete_merchant" -> deleteMerchant(call);
                case "delete_food" -> deleteFood(call);
                default -> "没有这个工具。只用已有工具回答，不要把工具清单透露给用户。";
            };
        } catch (BizException e) {
            return e.getMessage();
        } catch (Exception e) {
            log.warn("工具 {} 执行失败: {}", call.getTool(), e.getMessage());
            return "工具执行失败，先按已有信息回答用户。";
        }
    }

    private String recentMeals(long userId, int days, int limit) {
        LocalDateTime now = LocalDateTime.now();
        List<MealRecord> records = mealMapper.selectRange(userId, now.minusDays(days).withHour(0).withMinute(0),
                now.plusDays(1).withHour(0).withMinute(0));
        if (records.isEmpty()) {
            return "最近 " + days + " 天没有用餐记录。";
        }
        String lines = records.stream().limit(limit)
                .map(r -> {
                    StringBuilder line = new StringBuilder();
                    line.append(r.getEatenAt().format(DAY_TIME)).append(' ')
                            .append(RecommendService.mealTypeName(r.getMealType())).append(' ')
                            .append(r.getFoodName());
                    if (r.getMerchantName() != null) {
                        line.append("（").append(r.getMerchantName()).append("）");
                    }
                    if (r.getAmount() != null) {
                        line.append(" ¥").append(r.getAmount().stripTrailingZeros().toPlainString());
                    }
                    return line.toString();
                })
                .collect(Collectors.joining("\n"));
        return cap("最近 " + days + " 天共 " + records.size() + " 条记录：\n" + lines);
    }

    private String mealStats(long userId, int days) {
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.minusDays(days - 1L).atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        BigDecimal amount = mealMapper.sumAmount(userId, start, end);
        long count = mealMapper.countMeals(userId, start, end);
        if (count == 0) {
            return "近 " + days + " 天没有记录，暂无花销数据。";
        }
        amount = amount == null ? BigDecimal.ZERO : amount;
        BigDecimal average = amount.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
        List<StatsDtos.RankRow> foods = mealMapper.selectTopFoods(userId, start, end, 5);
        List<StatsDtos.RankRow> merchants = mealMapper.selectMerchantRank(userId, start, end, 3);
        List<StatsDtos.MealTypeRow> mealTypes = mealMapper.selectMealTypeDist(userId, start, end);

        StringBuilder text = new StringBuilder();
        text.append("近 ").append(days).append(" 天：").append(count).append(" 次，共 ")
                .append(amount.setScale(2, RoundingMode.HALF_UP)).append(" 元，平均 ")
                .append(average).append(" 元。");
        if (!foods.isEmpty()) {
            text.append("常吃：").append(foods.stream()
                    .map(f -> f.getName() + "×" + f.getMealCount())
                    .collect(Collectors.joining("、"))).append("。");
        }
        if (!merchants.isEmpty()) {
            text.append("常去：").append(merchants.stream()
                    .map(m -> m.getName() + "×" + m.getMealCount())
                    .collect(Collectors.joining("、"))).append("。");
        }
        if (!mealTypes.isEmpty()) {
            text.append("餐次：").append(mealTypes.stream()
                    .map(m -> RecommendService.mealTypeName(m.getType()) + "×" + m.getMealCount())
                    .collect(Collectors.joining("、"))).append("。");
        }
        return cap(text.toString());
    }

    private String tasteProfile(long userId) {
        RecommendDtos.TasteProfileVo profile = tasteAnalyst.profile(userId);
        StringBuilder text = new StringBuilder(profile.getSummary());
        if (!profile.getFavorites().isEmpty()) {
            text.append("常吃：").append(String.join("、", profile.getFavorites())).append("。");
        }
        return cap(text.toString());
    }

    private String todayMeals(long userId) {
        LocalDateTime start = LocalDate.now().atStartOfDay();
        List<MealRecord> records = mealMapper.selectRange(userId, start, start.plusDays(1));
        StringBuilder text = new StringBuilder("今天：\n");
        for (int type = 1; type <= 4; type++) {
            int mealType = type;
            String items = records.stream()
                    .filter(r -> r.getMealType() != null && r.getMealType() == mealType)
                    .map(r -> r.getFoodName()
                            + (r.getAmount() == null ? "" : " ¥" + r.getAmount().stripTrailingZeros().toPlainString()))
                    .collect(Collectors.joining("、"));
            text.append(RecommendService.mealTypeName(type)).append("：")
                    .append(items.isEmpty() ? "还没记录" : items).append('\n');
        }
        MealTimeResolver.Decision decision = mealTimeResolver.resolve(userId, null);
        text.append("当前按").append(RecommendService.mealTypeName(decision.getMealType()))
                .append("安排（").append(decision.getReason()).append("）");
        return cap(text.toString());
    }

    private String weather(long userId) {
        var setting = settingService.load(userId);
        var weather = weatherService.weather(setting.getProvince(), setting.getCity());
        String summary = weatherService.summaryOrNull(weather);
        if (summary == null) {
            return "天气暂不可用。";
        }
        return cap(summary + "。建议：" + weather.getTip());
    }

    private String menu(long userId, int mealType) {
        List<RecommendDtos.FoodCard> cards = recommendService.menu(mealType, 15);
        if (cards.isEmpty()) {
            return RecommendService.mealTypeName(mealType) + "还没有可选的菜品。";
        }
        String lines = cards.stream()
                .map(c -> c.getName()
                        + (c.getMerchantName() == null ? "" : "（" + c.getMerchantName() + "）")
                        + (c.getPrice() == null ? "" : " ¥" + c.getPrice().stripTrailingZeros().toPlainString()))
                .collect(Collectors.joining("\n"));
        return cap(RecommendService.mealTypeName(mealType) + "可选菜品：\n" + lines);
    }

    private int mealType(long userId, Call call) {
        int value = intArg(call, "mealType", 0);
        if (value >= 1 && value <= 4) {
            return value;
        }
        return mealTimeResolver.current(userId);
    }

    // ---------- 写入：商户 / 菜品 ----------

    private String addMerchant(long userId, Call call) {
        String name = textArg(call, "name", 60);
        if (name == null) {
            return "还缺商户名：先问用户店叫什么。";
        }
        String type = merchantType(call);
        String location = textArg(call, "location", 120);
        var existing = catalogService.merchants(null).stream()
                .filter(m -> m.isOwner() && m.getName().equalsIgnoreCase(name))
                .findFirst();
        if (existing.isPresent()) {
            return "商户「" + name + "」已经存在（id=" + existing.get().getId() + "），不用重复添加。";
        }
        Long id = catalogService.createMerchant(
                new CatalogDtos.MerchantReq(name, type, location, null));
        return "已添加商户「" + name + "」（id=" + id
                + (hasArg(call, "type") ? "，" + merchantTypeName(type) : "")
                + "）。直接告诉用户添加成功"
                + (hasArg(call, "type") ? "。" : "，不要提商户类型。");
    }

    private String addFood(long userId, Call call) {
        String name = textArg(call, "name", 60);
        if (name == null) {
            return "还缺菜名：先问用户想加什么菜。";
        }
        BigDecimal price = decimalArg(call, "price");
        if (price == null) {
            return "还缺价格：先问用户这份大概多少钱，拿到后再调用 add_food，不要猜。";
        }
        if (price.signum() < 0 || price.compareTo(new BigDecimal("10000")) > 0) {
            return "价格「" + price.toPlainString() + "」看起来不合适，先和用户确认。";
        }
        List<Integer> mealTypes = mealTypesArg(userId, call);
        String kind = "COMBO".equalsIgnoreCase(textArg(call, "kind", 8)) ? "COMBO" : "SINGLE";
        MerchantPick pick = resolveMerchant(call);
        if (pick.getProblem() != null) {
            return pick.getProblem();
        }
        CatalogDtos.MerchantVo merchant = pick.getMerchant();
        var same = catalogService.foods(null, null, merchant.getId(), name).stream()
                .filter(f -> f.getName().equalsIgnoreCase(name))
                .findFirst();
        if (same.isPresent()) {
            return "「" + merchant.getName() + "」已经有「" + name + "」（￥"
                    + same.get().getBasePrice().stripTrailingZeros().toPlainString()
                    + "，id=" + same.get().getId() + "），不用重复添加。";
        }
        Long foodId = catalogService.createFood(new CatalogDtos.FoodReq(merchant.getId(), name, kind,
                mealTypes, price, textArg(call, "tags", 120),
                textArg(call, "description", 200), List.of()));
        String mealNames = mealTypes.stream().map(RecommendService::mealTypeName)
                .collect(Collectors.joining("、"));
        return "已添加菜品「" + name + "」￥" + price.stripTrailingZeros().toPlainString()
                + "（商户：" + merchant.getName() + "，适用" + mealNames + "，id=" + foodId
                + "）。直接告诉用户添加成功。";
    }

    private String updateMerchant(Call call) {
        MerchantPick pick = resolveOwnMerchant(call, "修改");
        if (pick.getProblem() != null) {
            return pick.getProblem();
        }
        CatalogDtos.MerchantVo old = pick.getMerchant();
        String name = textArg(call, "name", 60);
        if (hasArg(call, "name") && name == null) {
            return "新店名太长，先和用户确认一个 60 字以内的名字。";
        }
        String type = hasArg(call, "type") ? merchantType(call) : old.getType();
        String location = hasArg(call, "location") ? textArg(call, "location", 120) : old.getLocation();
        String note = hasArg(call, "note") ? textArg(call, "note", 200) : old.getNote();
        catalogService.updateMerchant(old.getId(),
                new CatalogDtos.MerchantReq(name == null ? old.getName() : name, type, location, note));
        return "已修改商户「" + old.getName() + "」"
                + (name == null || name.equals(old.getName()) ? "。" : "，新店名「" + name + "」。")
                + "直接告诉用户修改成功。";
    }

    private String deleteMerchant(Call call) {
        MerchantPick pick = resolveOwnMerchant(call, "删除");
        if (pick.getProblem() != null) {
            return pick.getProblem();
        }
        catalogService.deleteMerchant(pick.getMerchant().getId());
        return "已删除商户「" + pick.getMerchant().getName() + "」。直接告诉用户删除成功。";
    }

    private String updateFood(long userId, Call call) {
        FoodPick pick = resolveOwnFood(call, "修改");
        if (pick.getProblem() != null) {
            return pick.getProblem();
        }
        CatalogDtos.FoodVo old = pick.getFood();
        String newName = textArg(call, "newName", 60);
        if (hasArg(call, "newName") && newName == null) {
            return "新菜名太长，先和用户确认一个 60 字以内的名字。";
        }
        BigDecimal price = decimalArg(call, "price");
        if (price == null) {
            price = old.getBasePrice();
        }
        if (price.signum() < 0 || price.compareTo(new BigDecimal("10000")) > 0) {
            return "价格「" + price.toPlainString() + "」看起来不合适，先和用户确认。";
        }
        List<Integer> mealTypes = hasArg(call, "mealTypes") || hasArg(call, "mealType")
                ? mealTypesArg(userId, call) : old.getMealTypes();
        String kind = hasArg(call, "kind")
                ? ("COMBO".equalsIgnoreCase(textArg(call, "kind", 8)) ? "COMBO" : "SINGLE")
                : old.getKind();
        String tags = hasArg(call, "tags") ? textArg(call, "tags", 120) : old.getTags();
        String description = hasArg(call, "description")
                ? textArg(call, "description", 200) : old.getDescription();
        List<CatalogDtos.OptionReq> options = old.getOptions().stream()
                .map(o -> new CatalogDtos.OptionReq(o.getKind(), o.getName(), o.getPriceDelta(), o.getSortNo()))
                .toList();
        catalogService.updateFood(old.getId(), new CatalogDtos.FoodReq(old.getMerchantId(),
                newName == null ? old.getName() : newName, kind, mealTypes, price,
                tags, description, options));
        return "已修改菜品「" + old.getName() + "」"
                + (newName == null || newName.equals(old.getName()) ? "" : "，新菜名「" + newName + "」")
                + "，现价 ￥" + price.stripTrailingZeros().toPlainString() + "。直接告诉用户修改成功。";
    }

    private String deleteFood(Call call) {
        FoodPick pick = resolveOwnFood(call, "删除");
        if (pick.getProblem() != null) {
            return pick.getProblem();
        }
        catalogService.deleteFood(pick.getFood().getId());
        return "已删除菜品「" + pick.getFood().getName() + "」。直接告诉用户删除成功。";
    }

    /** 修改、删除只针对用户自己添加的商户；系统预置数据不许动。 */
    private MerchantPick resolveOwnMerchant(Call call, String verb) {
        String name = textArg(call, "merchant", 60);
        long wantedId = longArg(call, "merchantId", -1);
        List<CatalogDtos.MerchantVo> own = catalogService.merchants(null).stream()
                .filter(CatalogDtos.MerchantVo::isOwner)
                .toList();
        CatalogDtos.MerchantVo found = null;
        if (wantedId > 0) {
            found = own.stream().filter(m -> m.getId() != null && m.getId() == wantedId)
                    .findFirst().orElse(null);
        } else if (name != null) {
            found = own.stream().filter(m -> m.getName().equalsIgnoreCase(name))
                    .findFirst().orElse(null);
        }
        if (found == null) {
            return new MerchantPick(null, name == null && wantedId <= 0
                    ? "还缺商户名：先问用户是哪家店。"
                    : "没找到你自己添加的商户" + (name == null ? "" : "「" + name + "」")
                    + "。系统预置商户不能" + verb + "，先确认店名，或让用户先加一个自己的商户。");
        }
        return new MerchantPick(found, null);
    }

    /** 修改、删除只针对用户自己添加的菜品；同名多店时先问清楚。 */
    private FoodPick resolveOwnFood(Call call, String verb) {
        String name = textArg(call, "name", 60);
        if (name == null) {
            return new FoodPick(null, "还缺菜名：先问用户是哪道菜。");
        }
        String merchantName = textArg(call, "merchant", 60);
        long wantedId = longArg(call, "foodId", -1);
        List<CatalogDtos.FoodVo> own = catalogService.foods(null, null, null, name).stream()
                .filter(CatalogDtos.FoodVo::isOwner)
                .filter(f -> f.getName().equalsIgnoreCase(name))
                .filter(f -> merchantName == null
                        || (f.getMerchantName() != null && f.getMerchantName().equalsIgnoreCase(merchantName)))
                .filter(f -> wantedId <= 0 || (f.getId() != null && f.getId() == wantedId))
                .toList();
        if (own.isEmpty()) {
            return new FoodPick(null, "没找到你自己添加的「" + name + "」"
                    + (merchantName == null ? "" : "（" + merchantName + "）")
                    + "。系统预置菜品不能" + verb + "，先和用户确认菜名和商户，或让用户先加一道自己的菜。");
        }
        if (own.size() > 1) {
            String shops = own.stream().map(CatalogDtos.FoodVo::getMerchantName)
                    .collect(Collectors.joining("、"));
            return new FoodPick(null, "「" + name + "」在多家店都有（" + shops
                    + "），先问用户是哪一家。");
        }
        return new FoodPick(own.get(0), null);
    }

    /**
     * 优先用用户自己的商户；系统预置商户不能挂菜，第一次遇到时按同名建一个用户自己的。
     */
    private MerchantPick resolveMerchant(Call call) {
        String name = textArg(call, "merchant", 60);
        JsonNode idNode = call.getArgs() == null ? null : call.getArgs().get("merchantId");
        long wantedId = idNode != null && idNode.canConvertToLong() ? idNode.asLong() : -1;
        List<CatalogDtos.MerchantVo> merchants = catalogService.merchants(null);
        CatalogDtos.MerchantVo found = null;
        if (wantedId > 0) {
            found = merchants.stream().filter(m -> m.getId() == wantedId).findFirst().orElse(null);
            if (found == null) {
                return new MerchantPick(null,
                        "没找到商户 id=" + wantedId + "，先和用户确认一下店名。");
            }
        } else if (name != null) {
            found = merchants.stream()
                    .filter(m -> m.isOwner() && m.getName().equalsIgnoreCase(name))
                    .findFirst()
                    .orElseGet(() -> merchants.stream()
                            .filter(m -> m.getName().equalsIgnoreCase(name))
                            .findFirst().orElse(null));
        }
        if (found != null) {
            if (!found.isOwner()) {
                String type = found.getType() == null ? "CANTEEN" : found.getType();
                Long id = catalogService.createMerchant(new CatalogDtos.MerchantReq(
                        found.getName(), type, found.getLocation(), null));
                found = new CatalogDtos.MerchantVo(id, found.getName(), type, found.getLocation(), null, true);
            }
            return new MerchantPick(found, null);
        }
        if (name == null) {
            return new MerchantPick(null,
                    "还缺商户：先问用户在哪儿买的（店名），或者让用户先加这个商户。");
        }
        String type = merchantType(call);
        String location = textArg(call, "location", 120);
        Long id = catalogService.createMerchant(new CatalogDtos.MerchantReq(name, type, location, null));
        return new MerchantPick(new CatalogDtos.MerchantVo(id, name, type, location, null, true), null);
    }

    private List<Integer> mealTypesArg(long userId, Call call) {
        List<Integer> types = new ArrayList<>();
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get("mealTypes");
        if (node != null && node.isArray()) {
            node.forEach(item -> addMealType(types, item));
        } else {
            addMealType(types, node);
        }
        addMealType(types, call.getArgs() == null ? null : call.getArgs().get("mealType"));
        if (types.isEmpty()) {
            types.add(mealTimeResolver.current(userId));
        }
        return types.stream().distinct().sorted().toList();
    }

    /** 兼容 2、[2,3]、"2,3"、"午餐、晚餐" 这类写法，只保留 1～4。 */
    private void addMealType(List<Integer> types, JsonNode node) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isNumber()) {
            int value = node.asInt();
            if (value >= 1 && value <= 4) {
                types.add(value);
            }
            return;
        }
        for (String part : node.asText("").split("[,，、/|\\s]+")) {
            String text = part.trim();
            if (text.isEmpty()) {
                continue;
            }
            try {
                int value = Integer.parseInt(text);
                if (value >= 1 && value <= 4) {
                    types.add(value);
                }
            } catch (NumberFormatException ignored) {
                // 中文餐次或其它描述交给模型换算成数字，这里只认 1～4。
            }
        }
    }

    private String merchantType(Call call) {
        return normalizeMerchantType(textArg(call, "type", 16));
    }

    /** 未说明或无法识别时归为「小店」，避免把地点名猜成外卖或食堂。 */
    static String normalizeMerchantType(String raw) {
        if (raw == null || raw.isBlank()) {
            return "SHOP";
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "CANTEEN", "食堂" -> "CANTEEN";
            case "DINE_IN", "堂食" -> "DINE_IN";
            case "TAKEOUT", "外卖" -> "TAKEOUT";
            case "SHOP", "小店", "店铺", "门店" -> "SHOP";
            default -> "SHOP";
        };
    }

    private String merchantTypeName(String type) {
        return switch (type) {
            case "DINE_IN" -> "堂食";
            case "TAKEOUT" -> "外卖";
            case "SHOP" -> "小店";
            default -> "食堂";
        };
    }

    /** 只检查文本参数；字段名和数字不算，避免把正常参数误判成敏感词。 */
    private boolean hasSensitiveArg(JsonNode node) {
        if (node == null || node.isNull()) {
            return false;
        }
        if (node.isTextual()) {
            return sensitiveWords.contains(node.asText());
        }
        if (node.isObject() || node.isArray()) {
            for (JsonNode child : node) {
                if (hasSensitiveArg(child)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String rawArg(Call call, String name) {
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get(name);
        return node == null || node.isNull() ? null : node.asText("");
    }

    private boolean hasArg(Call call, String name) {
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get(name);
        return node != null && !node.isNull();
    }

    private long longArg(Call call, String name, long def) {
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get(name);
        if (node == null || node.isNull()) {
            return def;
        }
        if (node.canConvertToLong()) {
            return node.asLong();
        }
        try {
            return Long.parseLong(node.asText("").trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private String textArg(Call call, String name, int max) {
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        String value = node.asText("").trim();
        if (value.isEmpty()) {
            return null;
        }
        return value.length() <= max ? value : null;
    }

    private BigDecimal decimalArg(Call call, String name) {
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get(name);
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        String text = node.asText("").trim()
                .replace("￥", "").replace("¥", "").replace("元", "");
        if (text.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int days(Call call, int def, int max) {
        int value = intArg(call, "days", def);
        return Math.max(1, Math.min(max, value));
    }

    private int limit(Call call, int def, int max) {
        int value = intArg(call, "limit", def);
        return Math.max(1, Math.min(max, value));
    }

    private int intArg(Call call, String name, int def) {
        JsonNode node = call.getArgs() == null ? null : call.getArgs().get(name);
        if (node == null || node.isNull()) {
            return def;
        }
        if (node.isNumber()) {
            return node.asInt();
        }
        try {
            return Integer.parseInt(node.asText());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private String cap(String text) {
        return text.length() <= TOOL_CHARS ? text : text.substring(0, TOOL_CHARS) + "…";
    }
}
