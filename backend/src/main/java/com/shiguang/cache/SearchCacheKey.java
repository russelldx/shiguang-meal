package com.shiguang.cache;

import java.time.Duration;

/** 联网搜索缓存：同名查询缓存 60 分钟。 */
public final class SearchCacheKey extends CacheKey {

    public static final String CACHE_NAME = "search";

    public SearchCacheKey() {
        super(CACHE_NAME, Duration.ofMinutes(60));
    }
}
