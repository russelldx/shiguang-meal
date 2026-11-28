package com.shiguang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sg_feed_item")
public class FeedItem {
    @TableId(type = IdType.AUTO)
    private Long id;
    private LocalDate feedDate;
    private String category;
    private String title;
    private String content;
    private String source;
    private Integer sortNo;
    private LocalDateTime createdAt;
}
