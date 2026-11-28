package com.shiguang.service;

import com.shiguang.domain.dto.HomeDtos;

/**
 * 天气查询：返回结构化的天气信息，供首页与推荐使用。
 */
public interface WeatherService {

    HomeDtos.WeatherVo weather(String province, String city);

    /** 模型/提示词里用的一行天气描述；不可用时返回 null。 */
    String summaryOrNull(HomeDtos.WeatherVo weather);
}
