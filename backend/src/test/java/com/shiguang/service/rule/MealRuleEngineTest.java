package com.shiguang.service.rule;

import com.shiguang.domain.entity.Food;
import com.shiguang.domain.dto.HomeDtos;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MealRuleEngineTest {

    private final MealRuleEngine engine = new MealRuleEngine();

    @Test
    void coldRainPrefersWarmNoodles() {
        HomeDtos.WeatherVo weather = weather("成都", "小雨", "5");
        Food noodle = food(1, "牛肉面", "汤面,牛肉", "12.00");
        Food salad = food(2, "鸡胸沙拉", "低卡,轻食", "22.00");

        MealRuleEngine.Verdict verdict = engine.evaluate(
                LocalDateTime.of(2026, 11, 23, 12, 0), 2, weather, null, null,
                Map.of(), List.of(noodle, salad));

        assertTrue(verdict.chips().contains("雨雪暖胃"));
        assertTrue(verdict.getScores().get(1L) > verdict.getScores().get(2L));
        assertEquals(1L, verdict.getTopPick().getId());
    }

    @Test
    void midAutumnPutsMooncakeFirst() {
        Food mooncake = food(1, "五仁月饼", "节日,甜", "8.00");
        Food noodle = food(2, "牛肉面", "汤面,牛肉", "12.00");

        MealRuleEngine.Verdict verdict = engine.evaluate(
                LocalDateTime.of(2026, 9, 25, 12, 0), 2, null, null, null,
                Map.of(), List.of(noodle, mooncake));

        assertTrue(verdict.chips().contains("中秋节"));
        assertEquals(1L, verdict.getFestivalPick().getId());
        assertEquals("中秋节", verdict.getFestivalName());
        assertEquals(1L, verdict.getTopPick().getId());
    }

    @Test
    void budgetKeepsExpensiveDishesOutOfTop() {
        Food fish = food(1, "酸菜鱼套餐", "川味,下饭", "22.00");
        Food tomatoNoodle = food(2, "番茄鸡蛋面", "清淡,暖胃", "9.00");
        Food vegetable = food(3, "清炒时蔬", "素食,清淡", "5.00");

        MealRuleEngine.Verdict verdict = engine.evaluate(
                LocalDateTime.of(2026, 11, 23, 12, 0), 2, null, null, new BigDecimal("10.00"),
                Map.of(), List.of(fish, tomatoNoodle, vegetable));

        assertTrue(verdict.chips().contains("预算 10 元"));
        assertTrue(verdict.getScores().get(1L) < 0);
        assertTrue(verdict.getTopPick().getBasePrice().compareTo(new BigDecimal("10.00")) <= 0);
    }

    @Test
    void spicyMoodLiftsSpicyDish() {
        Food spicyPot = food(1, "麻辣香锅", "辣,自选", "18.00");
        Food vegetable = food(2, "清炒时蔬", "素食,清淡", "5.00");

        MealRuleEngine.Verdict verdict = engine.evaluate(
                LocalDateTime.of(2026, 11, 23, 18, 0), 2, null, "想吃辣", null,
                Map.of(), List.of(spicyPot, vegetable));

        assertTrue(verdict.chips().contains("想吃辣"));
        assertTrue(verdict.getScores().get(1L) > verdict.getScores().get(2L));
        assertEquals(1L, verdict.getTopPick().getId());
    }

    @Test
    void refusingSpicyDoesNotTriggerSpicyRule() {
        Food vegetable = food(1, "清炒时蔬", "素食,清淡", "5.00");

        MealRuleEngine.Verdict verdict = engine.evaluate(
                LocalDateTime.of(2026, 11, 23, 18, 0), 2, null, "不辣，清淡点", null,
                Map.of(), List.of(vegetable));

        assertFalse(verdict.chips().contains("想吃辣"));
        assertTrue(verdict.chips().contains("想吃清淡"));
    }

    @Test
    void weekendAddsImprovementRule() {
        Food barbecue = food(1, "烤鱼套餐", "聚餐,烧烤", "38.00");
        Food rice = food(2, "红烧肉盖饭", "家常,下饭", "14.00");
        LocalDateTime saturday = LocalDateTime.of(2026, 11, 28, 18, 0);

        MealRuleEngine.Verdict verdict = engine.evaluate(
                saturday, 3, null, null, null, Map.of(), List.of(barbecue, rice));

        assertTrue(verdict.chips().contains("周末改善"));
        assertTrue(verdict.getScores().get(1L) > verdict.getScores().get(2L));
    }

    @Test
    void missingWeatherSkipsWeatherRules() {
        Food noodle = food(1, "牛肉面", "汤面,牛肉", "12.00");

        MealRuleEngine.Verdict verdict = engine.evaluate(
                LocalDateTime.of(2026, 11, 23, 8, 0), 2, null, null, null,
                Map.of(), List.of(noodle));

        assertFalse(verdict.chips().contains("雨雪暖胃"));
        assertFalse(verdict.chips().contains("天热清爽"));
    }

    private Food food(long id, String name, String tags, String price) {
        Food food = new Food();
        food.setId(id);
        food.setMerchantId(1L);
        food.setOwnerId(0L);
        food.setName(name);
        food.setKind("SINGLE");
        food.setMealTypes("1,2,3,4");
        food.setBasePrice(new BigDecimal(price));
        food.setTags(tags);
        food.setDescription("");
        food.setEnabled(1);
        return food;
    }

    private HomeDtos.WeatherVo weather(String city, String text, String temperature) {
        return new HomeDtos.WeatherVo(city, text, temperature, temperature, "60", "北风 2级", "");
    }
}
