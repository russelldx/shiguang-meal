package com.shiguang.service.recommend;

import com.shiguang.domain.entity.Food;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 随机推荐的取菜策略。
 *
 * <p>调用方只负责准备候选池与使用统计；具体挑哪几道由实现决定。
 * 新增算法时另写一个实现并注册为 Bean 即可，无需改动 {@code RecommendService}。</p>
 */
public interface RandomPickStrategy {

    /**
     * 从候选池中挑出若干道菜，第一道为主推荐。
     *
     * @param pool  当前餐次可选的食品库菜品
     * @param usage 菜品 ID 到使用情况的映射
     * @param now   当前时间，用于判断多久没吃
     * @param want  希望返回的数量
     */
    List<Food> pick(List<Food> pool, Map<Long, FoodUsage> usage, LocalDateTime now, int want);
}
