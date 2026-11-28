package com.shiguang.cache;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RedisKeysTest {

    @Test
    void springCachePrefixMatchesSpringLayout() {
        assertEquals("sg:cache:weather::", RedisKeys.WEATHER.prefix());
        assertEquals("sg:cache:search::", RedisKeys.SEARCH.prefix());
        assertEquals(Duration.ofMinutes(30), RedisKeys.WEATHER.ttl());
        assertEquals(Duration.ofMinutes(60), RedisKeys.SEARCH.ttl());
    }

    @Test
    void weekRankKeepsIsoWeekLayout() {
        assertEquals("sg:rank:week:2026-W48",
                RedisKeys.WEEK_RANK.key(LocalDate.of(2026, 11, 25)));
        assertEquals(Duration.ofDays(8), RedisKeys.WEEK_RANK.ttl());
    }

    @Test
    void aiRateLimitKeyCarriesUserAndMinute() {
        assertEquals("sg:ai:rl:7:202611251202",
                RedisKeys.AI_RATE_LIMIT.key(7L, LocalDateTime.of(2026, 11, 25, 12, 2)));
        assertEquals(Duration.ofMinutes(2), RedisKeys.AI_RATE_LIMIT.ttl());
    }

    @Test
    void lockKeyHasNoSuffix() {
        assertEquals("sg:lock:rank:rebuild", RedisKeys.RANK_LOCK.key());
        assertEquals(Duration.ofMinutes(2), RedisKeys.RANK_LOCK.ttl());
    }
}
