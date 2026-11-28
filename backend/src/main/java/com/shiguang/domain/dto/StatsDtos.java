package com.shiguang.domain.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统计查询：数据库行映射与接口出参。
 */
public final class StatsDtos {

    private StatsDtos() {
    }

    @Data
    public static class DailyRow {
        private LocalDate day;
        private Integer mealCount;
        private BigDecimal amount;
    }

    @Data
    public static class RankRow {
        private String name;
        private Integer mealCount;
        private BigDecimal amount;
    }

    @Data
    public static class MealTypeRow {
        private Integer type;
        private Integer mealCount;
    }

    /** 排行榜行：用户维度的记录次数。 */
    @Data
    public static class RankUserRow {
        private Long userId;
        private Integer mealCount;
    }

    /** 概览：区间花费、记录数、日均、预算使用率。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OverviewVo {

        private BigDecimal amount;
        private long mealCount;
        private BigDecimal averagePerMeal;
        private BigDecimal weeklyBudget;
        private Integer budgetPercent;
        private LocalDate from;
        private LocalDate to;
    }

    /** 日历视图的一行：每天几条、花了多少。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyVo {

        private LocalDate day;
        private int week;
        private int mealCount;
        private BigDecimal amount;
    }

    /** 统计页聚合：概览 + 每日 + 排行 + 餐次分布 + 常吃菜品。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatsVo {

        private OverviewVo overview;
        private List<DailyVo> daily;
        private List<RankRow> merchants;
        private List<MealTypeRow> mealTypes;
        private List<RankRow> foods;
    }
}
