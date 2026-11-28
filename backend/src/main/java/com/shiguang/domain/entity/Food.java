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
@TableName("sg_food")
public class Food {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long merchantId;
    private Long ownerId;
    private String name;
    private String kind;
    private String mealTypes;
    private BigDecimal basePrice;
    private String tags;
    private String description;
    private Integer enabled;
    @Version
    private Integer version;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
