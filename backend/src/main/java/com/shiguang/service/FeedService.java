package com.shiguang.service;

import com.shiguang.domain.dto.HomeDtos;

import java.util.List;

/**
 * 每日内容：首页的“饭桌冷知识 / 时令提醒 / 小灵感”。
 */
public interface FeedService {

    List<HomeDtos.FeedVo> today();
}
