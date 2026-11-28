package com.shiguang.service;

import com.shiguang.domain.dto.RecommendDtos;

/**
 * 口味分析：从用餐记录里归纳常吃、偏好与花费区间。
 */
public interface TasteAnalyst {

    RecommendDtos.TasteProfileVo profile(long userId);
}
