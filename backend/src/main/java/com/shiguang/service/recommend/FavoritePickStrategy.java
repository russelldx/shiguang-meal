package com.shiguang.service.recommend;

import com.shiguang.domain.entity.Food;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 常吃优先策略：吃得越多的菜权重越高，刚吃过的大幅降权，没吃过的保留一点机会。
 *
 * <p>权重 = √(次数 + 1) × 新鲜度。次数开平方是为了不让常吃的几道菜把结果完全锁死；
 * 新鲜度从今天的一成涨到三周以上的满值，这样「常吃」与「别连吃」能同时成立。
 * 没吃过的只给 0.05，保证任何吃过的菜都排在没见过的前面，新菜仅在常吃菜都刚吃过时补位。
 * 抽样为带权不放回，三次抽完正好是主推荐加两道备选。</p>
 */
@Component
public class FavoritePickStrategy implements RandomPickStrategy {

    private final Random random;

    public FavoritePickStrategy() {
        this(new Random());
    }

    /** 供单测注入固定种子。 */
    public FavoritePickStrategy(Random random) {
        this.random = random;
    }

    @Override
    public List<Food> pick(List<Food> pool, Map<Long, FoodUsage> usage,
                           LocalDateTime now, int want) {
        List<Food> remaining = new ArrayList<>(pool);
        int take = Math.min(Math.max(want, 0), remaining.size());
        List<Food> picked = new ArrayList<>(take);
        while (picked.size() < take) {
            double[] weights = new double[remaining.size()];
            double total = 0;
            for (int i = 0; i < remaining.size(); i++) {
                weights[i] = weightOf(usageOf(usage, remaining.get(i).getId()), now);
                total += weights[i];
            }
            double target = random.nextDouble() * total;
            int index = 0;
            while (index < weights.length - 1 && target >= weights[index]) {
                target -= weights[index];
                index++;
            }
            picked.add(remaining.remove(index));
        }
        return picked;
    }

    /** 单道菜的抽取权重：常吃程度 × 新鲜度。 */
    public static double weightOf(FoodUsage usage, LocalDateTime now) {
        double popularity = Math.sqrt(usage.getCount() + 1.0);
        if (usage.getLast() == null) {
            return popularity * 0.05;
        }
        long days = Math.max(0, Duration.between(usage.getLast(), now).toDays());
        double freshness = 0.1 + 0.9 * Math.min(days, 21) / 21.0;
        return popularity * freshness;
    }

    private static FoodUsage usageOf(Map<Long, FoodUsage> usage, Long foodId) {
        return foodId == null ? FoodUsage.NONE : usage.getOrDefault(foodId, FoodUsage.NONE);
    }
}
