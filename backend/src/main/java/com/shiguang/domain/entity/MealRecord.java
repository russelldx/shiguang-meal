package com.shiguang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sg_meal_record")
public class MealRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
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
    private String clientToken;
    @Version
    private Integer version;
    @TableLogic
    private Integer deleted;
    private LocalDateTime eatenAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
