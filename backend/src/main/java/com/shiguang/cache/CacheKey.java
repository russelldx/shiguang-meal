package com.shiguang.cache;

import java.time.Duration;

/**
 * Spring Cache 区域键：{@code sg:cache:<区域名>::<业务键>}。
 *
 * <p>区域名与 Spring 的 {@code @Cacheable(cacheNames = ...)} 一一对应，
 * 过期时间由具体区域类给出，{@code RedisConfig} 据此统一注册。</p>
 */
public class CacheKey extends RedisKeyPrefix {

    private final String cacheName;

    protected CacheKey(String cacheName, Duration ttl) {
        super(CACHE_ROOT + cacheName + "::", ttl);
        this.cacheName = cacheName;
    }

    public String cacheName() {
        return cacheName;
    }
}
