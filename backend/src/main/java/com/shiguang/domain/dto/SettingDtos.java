package com.shiguang.domain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 用户设置：本周花费开关、周预算、天气城市、聊天上下文限额。
 */
public final class SettingDtos {

    private SettingDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettingReq {

        @Min(value = 0, message = "开关取值只能是 0 或 1")
        @Max(value = 1, message = "开关取值只能是 0 或 1")
        private Integer showWeekSpending;

        @DecimalMin(value = "0.00", message = "预算不能为负")
        private BigDecimal weeklyBudget;

        @Size(max = 32)
        private String province;

        @Size(max = 32)
        private String city;

        @Min(value = 1000, message = "上下文限额不能少于 1000 字")
        @Max(value = 400000, message = "上下文限额最多 400000 字")
        private Integer chatContextLimit;

        @Min(value = 0, message = "开关取值只能是 0 或 1")
        @Max(value = 1, message = "开关取值只能是 0 或 1")
        private Integer agentAllowAdd;

        @Min(value = 0, message = "开关取值只能是 0 或 1")
        @Max(value = 1, message = "开关取值只能是 0 或 1")
        private Integer agentAllowUpdate;

        @Min(value = 0, message = "开关取值只能是 0 或 1")
        @Max(value = 1, message = "开关取值只能是 0 或 1")
        private Integer agentAllowDelete;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SettingVo {

        private Integer showWeekSpending;
        private BigDecimal weeklyBudget;
        private String province;
        private String city;
        private Integer chatContextLimit;
        private Integer agentAllowAdd;
        private Integer agentAllowUpdate;
        private Integer agentAllowDelete;
    }
}
