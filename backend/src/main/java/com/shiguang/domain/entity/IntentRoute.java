package com.shiguang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sg_intent_route")
public class IntentRoute {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String routeCode;
    private String routeName;
    private String matchType;
    private String keywords;
    private String action;
    private String tools;
    private String promptTemplate;
    private Integer priority;
    private Integer enabled;
    @Version
    private Integer version;
    @TableLogic
    private Integer deleted;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
