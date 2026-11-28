package com.shiguang.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

/**
 * 日期范围工具：统一周/月口径，周从周一开始。
 */
public final class DateRanges {

    private DateRanges() {
    }

    /** 左闭右开的日期区间。 */
    @Getter
    @AllArgsConstructor
    public static class Range {
        private final LocalDateTime from;
        private final LocalDateTime to;
    }

    public static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
    }

    public static Range ofPreset(String preset) {
        LocalDate today = LocalDate.now();
        LocalDate start = "month".equalsIgnoreCase(preset)
                ? today.withDayOfMonth(1)
                : weekStart(today);
        // 预设区间覆盖到今天结束，与记录列表口径一致；不做“只到此刻”的截断。
        return new Range(start.atStartOfDay(), today.plusDays(1).atStartOfDay());
    }

    public static Range ofDates(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new BizException("请选择起止日期");
        }
        if (from.isAfter(to)) {
            throw new BizException("开始日期不能晚于结束日期");
        }
        return new Range(from.atStartOfDay(), to.plusDays(1).atStartOfDay());
    }

    public static LocalDate parseDate(String value, String field) {
        try {
            return LocalDate.parse(value);
        } catch (Exception e) {
            throw new BizException(field + "格式应为 yyyy-MM-dd");
        }
    }
}
