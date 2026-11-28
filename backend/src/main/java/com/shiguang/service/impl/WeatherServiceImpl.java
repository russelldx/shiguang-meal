package com.shiguang.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shiguang.cache.WeatherCacheKey;
import com.shiguang.domain.dto.HomeDtos;
import com.shiguang.service.WeatherService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * 天气：使用公开的腾讯天气接口，中文返回，无需密钥。
 *
 * <p>结果缓存 30 分钟并按城市保留；抓取失败或字段缺失时返回占位对象，
 * 调用方据此决定是否在推荐里引用天气。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WeatherServiceImpl implements WeatherService {

    private final @Qualifier("externalRestClient") RestClient restClient;
    private final ObjectMapper objectMapper;

    @Cacheable(cacheNames = WeatherCacheKey.CACHE_NAME, key = "#province + ':' + #city",
            unless = "#result == null")
    @Override
    public HomeDtos.WeatherVo weather(String province, String city) {
        try {
            String body = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .scheme("https").host("wis.qq.com").path("/weather/common")
                            .queryParam("source", "pc")
                            .queryParam("weather_type", "observe")
                            .queryParam("province", province)
                            .queryParam("city", city)
                            .build())
                    .retrieve()
                    .body(String.class);
            JsonNode observe = objectMapper.readTree(body).path("data").path("observe");
            if (observe.isMissingNode() || observe.isEmpty()) {
                return placeholder(city);
            }
            String text = observe.path("weather").asText("多云");
            String degree = observe.path("degree").asText("--");
            String direction = observe.path("wind_direction_name").asText("");
            String power = observe.path("wind_power").asText("");
            String wind = (direction + (power.isBlank() ? "" : " " + power + "级")).trim();
            return new HomeDtos.WeatherVo(city, text, degree,
                    observe.path("feel").asText(degree),
                    observe.path("humidity").asText("--"),
                    wind,
                    tip(text, degree));
        } catch (Exception e) {
            log.warn("天气获取失败 {} {}: {}", province, city, e.getMessage());
            return placeholder(city);
        }
    }

    /** 供 AI 提示词使用的简短天气描述；占位数据返回 null，避免误导模型。 */
    @Override
    public String summaryOrNull(HomeDtos.WeatherVo weather) {
        if (weather == null || weather.getTemperature() == null || "--".equals(weather.getTemperature())) {
            return null;
        }
        return weather.getCity() + " " + weather.getText() + " " + weather.getTemperature() + "℃";
    }

    private HomeDtos.WeatherVo placeholder(String city) {
        return new HomeDtos.WeatherVo(city, "天气暂不可用", "--", "--", "--", "", "出门前看一眼窗外更靠谱");
    }

    private String tip(String text, String degree) {
        if (text.contains("雨")) {
            return "有雨，带伞；来碗热汤面正好";
        }
        if (text.contains("雪")) {
            return "下雪天，吃点热乎的";
        }
        if (text.contains("晴") && parseInt(degree) >= 30) {
            return "天热，清爽的轻食或凉面更合适";
        }
        if (parseInt(degree) <= 8) {
            return "降温了，汤面、砂锅类暖胃";
        }
        return "天气还行，按心情吃";
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 20;
        }
    }
}
