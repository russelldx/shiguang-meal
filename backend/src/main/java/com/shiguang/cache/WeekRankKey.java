package com.shiguang.cache;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.Locale;

/** 本周记录榜：按 ISO 自然周分键，保留 8 天覆盖整周与跨周重建。 */
public final class WeekRankKey extends RedisKeyPrefix {

    private static final DateTimeFormatter WEEK_FORMAT =
            DateTimeFormatter.ofPattern("YYYY-'W'ww", Locale.ROOT);

    public WeekRankKey() {
        super("sg:rank:week:", Duration.ofDays(8));
    }

    /** 任意一天对应它所在周的周一键。 */
    public String key(LocalDate date) {
        LocalDate monday = date.with(WeekFields.ISO.dayOfWeek(), 1);
        return key(monday.format(WEEK_FORMAT));
    }
}
