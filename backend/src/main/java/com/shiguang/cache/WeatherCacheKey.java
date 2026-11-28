package com.shiguang.cache;

import java.time.Duration;

/** 天气缓存：按省份与城市缓存 30 分钟。 */
public final class WeatherCacheKey extends CacheKey {

    public static final String CACHE_NAME = "weather";

    public WeatherCacheKey() {
        super(CACHE_NAME, Duration.ofMinutes(30));
    }
}
