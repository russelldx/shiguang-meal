package com.shiguang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("sg_user_setting")
public class UserSetting {
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private Integer showWeekSpending;
    private BigDecimal weeklyBudget;
    private String province;
    private String city;
    private Integer chatContextLimit;
    /** AI 能否新增菜品与商户，默认允许。 */
    private Integer agentAllowAdd;
    /** AI 能否修改菜品与商户，默认关闭。 */
    private Integer agentAllowUpdate;
    /** AI 能否删除菜品与商户，默认关闭。 */
    private Integer agentAllowDelete;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
