package com.shiguang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sg_agent_run")
public class AgentRun {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long conversationId;
    private String routeCode;
    private String matchedBy;
    private String message;
    private Integer latencyMs;
    private Integer success;
    private String errorMsg;
    private LocalDateTime createdAt;
}
