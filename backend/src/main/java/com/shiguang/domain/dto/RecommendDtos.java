package com.shiguang.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 推荐结果：随机、最近、聚类画像与 AI 推荐共用卡片结构。
 */
public final class RecommendDtos {

    private RecommendDtos() {
    }

    /** 推荐卡片：foodId 为空表示这是用户手记的临时食物。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FoodCard {

        private Long foodId;
        private String name;
        private String merchantName;
        private String kind;
        private BigDecimal price;
        private String reason;
        private Integer lastEatenDays;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RandomVo {

        private FoodCard pick;
        private List<FoodCard> alternatives;
        private String tip;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RecentVo {

        private List<FoodCard> items;
        private String summary;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ClusterVo {

        private String label;
        private String description;
        private int count;
        private List<String> foods;
        private String mealHint;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TasteProfileVo {

        private String summary;
        private int totalRecords;
        private List<ClusterVo> clusters;
        private List<String> favorites;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiRecommendReq {

        @Min(value = 1, message = "餐次不合法")
        @Max(value = 4, message = "餐次不合法")
        private Integer mealType;

        @Size(max = 100, message = "口味描述过长")
        private String mood;

        @DecimalMin(value = "0.00", message = "预算不能为负")
        private BigDecimal budget;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiRecommendVo {

        private List<FoodCard> items;
        private String summary;
        private String source;
        private boolean fallback;
        private LocalDateTime generatedAt;
        private List<String> rules;
    }

    /** 内部使用：AI 返回的结构化候选，再与服务端校验后的菜品合并。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiPick {

        private Long foodId;
        private String reason;
    }
}
