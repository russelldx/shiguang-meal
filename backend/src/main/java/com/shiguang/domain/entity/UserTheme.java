package com.shiguang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sg_user_theme")
public class UserTheme {
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;
    private String preset;
    private String style;
    private String primaryColor;
    private String accentColor;
    private String backgroundUrl;
    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
