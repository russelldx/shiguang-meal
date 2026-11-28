package com.shiguang.cache;

import java.time.Duration;

/** 排行榜重建的分布式锁：固定键，2 分钟自动过期。 */
public final class RankRebuildLockKey extends RedisKeyPrefix {

    public RankRebuildLockKey() {
        super("sg:lock:rank:rebuild", Duration.ofMinutes(2));
    }

    public String key() {
        return key(null);
    }
}
