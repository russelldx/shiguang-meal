package com.shiguang.service;

import com.shiguang.domain.dto.HomeDtos;

/**
 * 首页聚合：一次请求拿到问候、天气、本周花费、今日推荐、每日内容。
 */
public interface HomeService {

    HomeDtos.HomeVo home(Integer requestedMealType);

    boolean hasMealToday(long userId);
}
