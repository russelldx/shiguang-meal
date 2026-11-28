package com.shiguang.domain.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 食品库：商户、菜品、选项、字典。
 */
public final class CatalogDtos {

    private CatalogDtos() {
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MerchantReq {

        @NotBlank(message = "请填写商户名")
        @Size(max = 60)
        private String name;

        @NotBlank(message = "请选择商户类型")
        @Pattern(regexp = "CANTEEN|DINE_IN|TAKEOUT|SHOP", message = "商户类型不合法")
        private String type;

        @Size(max = 120)
        private String location;

        @Size(max = 200)
        private String note;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MerchantVo {

        private Long id;
        private String name;
        private String type;
        private String location;
        private String note;
        private boolean owner;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionReq {

        @NotBlank(message = "请选择选项类型")
        @Pattern(regexp = "FLAVOR|COMPONENT", message = "选项类型只能是 FLAVOR/COMPONENT")
        private String kind;

        @NotBlank(message = "请填写选项名")
        @Size(max = 40)
        private String name;

        @DecimalMin(value = "0.00", message = "加价不能为负")
        private BigDecimal priceDelta;

        private Integer sortNo;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OptionVo {

        private Long id;
        private String kind;
        private String name;
        private BigDecimal priceDelta;
        private Integer sortNo;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FoodReq {

        @NotNull(message = "请选择商户")
        private Long merchantId;

        @NotBlank(message = "请填写菜品名")
        @Size(max = 60)
        private String name;

        @NotBlank(message = "请选择套餐或单品")
        @Pattern(regexp = "COMBO|SINGLE", message = "类型只能是 COMBO/SINGLE")
        private String kind;

        @NotNull(message = "请选择适用餐次")
        @Size(min = 1, max = 4, message = "至少选择一个餐次")
        private List<Integer> mealTypes;

        @NotNull(message = "请填写价格")
        @DecimalMin(value = "0.00", message = "价格不能为负")
        private BigDecimal basePrice;

        @Size(max = 120)
        private String tags;

        @Size(max = 200)
        private String description;

        @Valid
        private List<OptionReq> options;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FoodVo {

        private Long id;
        private Long merchantId;
        private String merchantName;
        private boolean owner;
        private String name;
        private String kind;
        private List<Integer> mealTypes;
        private BigDecimal basePrice;
        private String tags;
        private String description;
        private List<OptionVo> options;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DictReq {

        @NotBlank(message = "请选择字典类型")
        @Pattern(regexp = "TAG|FLAVOR|COMBO_TYPE", message = "字典类型不合法")
        private String kind;

        @NotBlank(message = "请填写字典值")
        @Size(max = 40)
        private String label;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DictVo {

        private Long id;
        private String kind;
        private String label;
        private Integer sortNo;
        private boolean owner;
    }
}
