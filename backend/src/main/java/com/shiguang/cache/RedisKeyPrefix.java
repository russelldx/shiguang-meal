package com.shiguang.cache;

import java.time.Duration;

/**
 * Redis 键前缀基类：前缀与过期时间作为成员，业务侧只调方法，不拼魔法值。
 *
 * <p>同一套规则也用于 Spring Cache 的区域键（见 {@link CacheKey}），
 * 便于和 sa-token 会话键、排行榜 ZSET 共用一个库而不互相干扰。</p>
 */
public abstract class RedisKeyPrefix {

    /** 业务缓存统一前缀。 */
    public static final String CACHE_ROOT = "sg:cache:";

    private final String prefix;
    private final Duration ttl;

    protected RedisKeyPrefix(String prefix, Duration ttl) {
        this.prefix = prefix;
        this.ttl = ttl;
    }

    public String prefix() {
        return prefix;
    }

    public Duration ttl() {
        return ttl;
    }

    /** 拼接完整键；锁这类前缀本身就是完整键的，传空即返回前缀。 */
    public String key(String suffix) {
        return suffix == null || suffix.isEmpty() ? prefix : prefix + suffix;
    }

    /** 按前缀清理时使用的匹配模式。 */
    public String wildcard() {
        return prefix + "*";
    }
}
