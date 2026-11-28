package com.shiguang.agent.tool;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 只读工具：查当前用户自己的用餐记录、口味、天气与可选菜品。
 *
 * <p>参数只表达“查什么、查多少”，用户维度由工具上下文决定，
 * 模型无法指定别人的数据。</p>
 */
@Component
@RequiredArgsConstructor
public class MealReadTools {

    private final ToolInvoker invoker;

    @Tool(name = "recent_meals", description = "查最近吃过的菜、商户、价格与餐次，默认 7 天 8 条")
    public String recentMeals(
            @ToolParam(description = "回看天数，1～30，默认 7", required = false) Integer days,
            @ToolParam(description = "最多返回条数，1～20，默认 8", required = false) Integer limit,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("days", days);
        args.put("limit", limit);
        return invoker.call(context, "recent_meals", args);
    }

    @Tool(name = "meal_stats", description = "查最近一段时间的用餐次数、花销、均价、常吃与常去")
    public String mealStats(
            @ToolParam(description = "统计天数，1～90，默认 7", required = false) Integer days,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("days", days);
        return invoker.call(context, "meal_stats", args);
    }

    @Tool(name = "taste_profile", description = "查口味画像与常吃菜品，用于回答“我最近口味怎么样”")
    public String tasteProfile(ToolContext context) {
        return invoker.call(context, "taste_profile", new LinkedHashMap<>());
    }

    @Tool(name = "today_meals", description = "查今天吃了什么、还差哪一餐，以及当前按哪一餐安排")
    public String todayMeals(ToolContext context) {
        return invoker.call(context, "today_meals", new LinkedHashMap<>());
    }

    @Tool(name = "weather", description = "查当前城市的天气与用餐建议")
    public String weather(ToolContext context) {
        return invoker.call(context, "weather", new LinkedHashMap<>());
    }

    @Tool(name = "menu", description = "查某个餐次可选的菜品与价格，不传餐次时按当前餐次")
    public String menu(
            @ToolParam(description = "餐次：1 早餐、2 午餐、3 晚餐、4 加餐，默认当前餐次", required = false) Integer mealType,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("mealType", mealType);
        return invoker.call(context, "menu", args);
    }

    @Tool(name = "query_data", description = "统计、排行、对比、某段时间分析时写只读 SELECT，表结构与规则见系统提示词；会自动限定当前用户")
    public String queryData(
            @ToolParam(description = "一条只读 SELECT，不要写 user_id 条件，不要写分号") String sql,
            ToolContext context) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("sql", sql);
        return invoker.call(context, "query_data", args);
    }
}
