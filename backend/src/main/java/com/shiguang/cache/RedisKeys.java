package com.shiguang.cache;

import java.util.List;

/**
 * 所有 Redis 键的统一入口：业务代码从这里取键实例，不再各自拼字符串。
 */
public final class RedisKeys {

    /** Spring Cache 的天气区域。 */
    public static final WeatherCacheKey WEATHER = new WeatherCacheKey();
    /** Spring Cache 的联网搜索区域。 */
    public static final SearchCacheKey SEARCH = new SearchCacheKey();
    /** 本周记录榜 ZSET。 */
    public static final WeekRankKey WEEK_RANK = new WeekRankKey();
    /** 排行榜重建锁。 */
    public static final RankRebuildLockKey RANK_LOCK = new RankRebuildLockKey();
    /** AI 调用限流计数器。 */
    public static final AiRateLimitKey AI_RATE_LIMIT = new AiRateLimitKey();

    private static final List<CacheKey> SPRING_CACHES = List.of(WEATHER, SEARCH);

    private RedisKeys() {
    }

    /** 交给 Spring Cache 注册区域与过期时间。 */
    public static List<CacheKey> springCaches() {
        return SPRING_CACHES;
    }
}
