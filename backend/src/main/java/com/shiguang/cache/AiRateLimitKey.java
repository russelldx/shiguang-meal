package com.shiguang.cache;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** AI 调用限流：按用户与分钟分键，2 分钟自然过期。 */
public final class AiRateLimitKey extends RedisKeyPrefix {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    public AiRateLimitKey() {
        super("sg:ai:rl:", Duration.ofMinutes(2));
    }

    public String key(long userId, LocalDateTime now) {
        return key(userId + ":" + now.format(MINUTE));
    }
}
