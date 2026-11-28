package com.shiguang.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 首页聚合：问候、天气、本周花费、今日推荐、每日内容。
 */
public final class HomeDtos {

    private HomeDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WeatherVo {

        private String city;
        private String text;
        private String temperature;
        private String feelsLike;
        private String humidity;
        private String wind;
        private String tip;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeedVo {

        private Long id;
        private String category;
        private String title;
        private String content;
        private String source;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HomeVo {

        private String greeting;
        private LocalDate date;
        private String weekday;
        private WeatherVo weather;
        private boolean showWeekSpending;
        private BigDecimal weekSpending;
        private BigDecimal weeklyBudget;
        private long weekMealCount;
        private long todayMealCount;
        private int mealType;
        private RecommendDtos.RandomVo todayPick;
        private List<RecommendDtos.RecentVo> recent;
        private List<HomeDtos.FeedVo> feeds;
        private String tasteSummary;
        private boolean aiEnabled;
    }

    /** 轻量问候语，不依赖外部服务。 */
    public static String greetingOf(int hour) {
        if (hour < 5) {
            return "夜宵时间，吃点暖的";
        }
        if (hour < 9) {
            return "早上好，今天想吃点什么";
        }
        if (hour < 11) {
            return "上午好，先想想午饭";
        }
        if (hour < 14) {
            return "午饭时间到了";
        }
        if (hour < 17) {
            return "下午好，来点小食";
        }
        if (hour < 21) {
            return "晚饭吃什么";
        }
        return "夜深了，别忘了记录";
    }
}
