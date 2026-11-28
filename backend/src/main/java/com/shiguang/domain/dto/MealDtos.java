package com.shiguang.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 吃饭记录：写入时允许直接引用菜品与选项，服务端会落快照；
 * 也允许完全手填（临时吃的东西没进食品库）。
 */
public final class MealDtos {

    private MealDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MealReq {

        @Size(max = 64, message = "幂等令牌过长")
        private String clientToken;

        private Long merchantId;
        private Long foodId;
        private List<Long> optionIds;

        @NotNull(message = "请选择餐次")
        @Min(value = 1, message = "餐次不合法")
        @Max(value = 4, message = "餐次不合法")
        private Integer mealType;

        @DecimalMin(value = "0.00", message = "金额不能为负")
        private BigDecimal amount;

        @Min(value = 1, message = "评分 1-5")
        @Max(value = 5, message = "评分 1-5")
        private Integer rating;

        @Size(max = 200, message = "备注过长")
        private String note;

        private LocalDateTime eatenAt;

        @Size(max = 60, message = "商户名过长")
        private String merchantName;

        @Size(max = 60, message = "菜品名过长")
        private String foodName;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MealVo {

        private Long id;
        private Long merchantId;
        private String merchantName;
        private Long foodId;
        private String foodName;
        private String foodKind;
        private String optionSummary;
        private Integer mealType;
        private BigDecimal amount;
        private Integer rating;
        private String note;
        private LocalDateTime eatenAt;
        private LocalDateTime createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MealPageItems {

        private List<MealVo> list;
        private long total;
        private int page;
        private int size;
    }
}
