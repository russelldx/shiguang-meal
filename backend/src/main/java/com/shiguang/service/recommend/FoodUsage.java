package com.shiguang.service.recommend;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * 一道菜在某个餐次下的使用情况。
 *
 * <p>last 为最后一次吃的时间，没吃过为 null；count 是统计窗口内的次数。</p>
 */
@Getter
@AllArgsConstructor
public class FoodUsage {

    public static final FoodUsage NONE = new FoodUsage(null, 0);

    private final LocalDateTime last;
    private final int count;

    /** 合并同菜的两段统计：次数相加，取较晚的一次。 */
    public FoodUsage plus(FoodUsage other) {
        if (other == null) {
            return this;
        }
        LocalDateTime newest = last;
        if (newest == null || (other.last != null && other.last.isAfter(newest))) {
            newest = other.last;
        }
        return new FoodUsage(newest, count + other.count);
    }
}
