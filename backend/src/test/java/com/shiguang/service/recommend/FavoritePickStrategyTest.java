package com.shiguang.service.recommend;

import com.shiguang.domain.entity.Food;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 常吃优先策略：吃得多的更容易中，刚吃过的降权，结果不重样。 */
class FavoritePickStrategyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 24, 12, 0);

    private final FavoritePickStrategy strategy = new FavoritePickStrategy(new Random(20261124));

    @Test
    void frequentFoodWinsMostDraws() {
        List<Food> pool = List.of(food(1), food(2), food(3));
        Map<Long, FoodUsage> usage = Map.of(
                1L, new FoodUsage(NOW.minusDays(10), 30),
                2L, new FoodUsage(NOW.minusDays(10), 1));
        FavoritePickStrategy seeded = new FavoritePickStrategy(new Random(20261124));

        int favorite = 0;
        for (int round = 0; round < 500; round++) {
            List<Food> picked = seeded.pick(pool, usage, NOW, 3);
            assertEquals(3, picked.size());
            if (picked.get(0).getId() == 1L) {
                favorite++;
            }
        }

        assertTrue(favorite > 250, "常吃的那道应明显更容易排第一，实际 " + favorite);
    }

    @Test
    void favoriteEatenTodayYieldsToFreshDishes() {
        FoodUsage favoriteOld = new FoodUsage(NOW.minusDays(10), 30);
        FoodUsage favoriteToday = new FoodUsage(NOW, 30);
        FoodUsage rareOld = new FoodUsage(NOW.minusDays(10), 1);

        assertTrue(FavoritePickStrategy.weightOf(favoriteOld, NOW)
                > FavoritePickStrategy.weightOf(rareOld, NOW), "常吃的权重应高于少吃的");
        assertTrue(FavoritePickStrategy.weightOf(favoriteToday, NOW)
                < FavoritePickStrategy.weightOf(rareOld, NOW), "今天刚吃过应先让位");

        List<Food> pool = List.of(food(1), food(2), food(3));
        Map<Long, FoodUsage> usage = Map.of(
                1L, favoriteToday,
                2L, rareOld);
        FavoritePickStrategy seeded = new FavoritePickStrategy(new Random(7));
        int favoriteFirst = 0;
        for (int round = 0; round < 300; round++) {
            List<Food> picked = seeded.pick(pool, usage, NOW, 3);
            if (picked.get(0).getId() == 1L) {
                favoriteFirst++;
            }
        }
        assertTrue(favoriteFirst < 150, "刚吃过的常吃菜不应反复排第一，实际 " + favoriteFirst);
    }

    @Test
    void olderFoodOutweighsRecentAtSameFrequency() {
        FoodUsage old = new FoodUsage(NOW.minusDays(20), 3);
        FoodUsage recent = new FoodUsage(NOW.minusDays(1), 3);
        assertTrue(FavoritePickStrategy.weightOf(old, NOW)
                > FavoritePickStrategy.weightOf(recent, NOW));
    }

    @Test
    void neverEatenGetsModestWeight() {
        double never = FavoritePickStrategy.weightOf(FoodUsage.NONE, NOW);
        double eatenOnceAWeekAgo = FavoritePickStrategy.weightOf(
                new FoodUsage(NOW.minusDays(7), 1), NOW);
        double frequentOld = FavoritePickStrategy.weightOf(
                new FoodUsage(NOW.minusDays(30), 20), NOW);
        assertTrue(never < frequentOld, "没吃过的不能压过常吃的");
        assertTrue(never < eatenOnceAWeekAgo, "常吃仍应排在没吃过的前面");
        assertTrue(never > 0, "没吃过的仍应有机会出现");
    }

    @Test
    void picksAreDistinctAndSmallPoolIsKeptWhole() {
        List<Food> pool = List.of(food(1), food(2));
        List<Food> picked = strategy.pick(pool, Map.of(), NOW, 3);
        assertEquals(2, picked.size());
        assertNotEquals(picked.get(0).getId(), picked.get(1).getId());
    }

    private Food food(long id) {
        Food food = new Food();
        food.setId(id);
        food.setName("菜" + id);
        return food;
    }
}
