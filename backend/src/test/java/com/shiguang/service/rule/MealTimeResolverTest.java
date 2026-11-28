package com.shiguang.service.rule;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MealTimeResolverTest {

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 11, 23, hour, minute);
    }

    @Test
    void earlyMorningIsBreakfast() {
        var decision = MealTimeResolver.decide(null, Set.of(), at(7, 30));
        assertEquals(1, decision.getMealType());
    }

    @Test
    void tenTwentyNineIsStillBreakfast() {
        var decision = MealTimeResolver.decide(null, Set.of(), at(10, 29));
        assertEquals(1, decision.getMealType());
        assertTrue(decision.getReason().contains("早饭"));
    }

    @Test
    void tenThirtyMovesToLunch() {
        assertEquals(2, MealTimeResolver.decide(null, Set.of(), at(10, 30)).getMealType());
        assertEquals(2, MealTimeResolver.decide(null, Set.of(1), at(10, 30)).getMealType());
    }

    @Test
    void noonIsLunch() {
        assertEquals(2, MealTimeResolver.decide(null, Set.of(), at(11, 20)).getMealType());
    }

    @Test
    void missingLunchAtAfternoonStaysLunch() {
        var decision = MealTimeResolver.decide(null, Set.of(1), at(15, 10));
        assertEquals(2, decision.getMealType());
        assertTrue(decision.getReason().contains("午饭"));
    }

    @Test
    void lunchDoneBeforeDinnerIsSnack() {
        var decision = MealTimeResolver.decide(null, Set.of(1, 2), at(15, 10));
        assertEquals(4, decision.getMealType());
        assertTrue(decision.getReason().contains("晚饭"));
    }

    @Test
    void fiveTwentyNineIsStillNotDinner() {
        assertEquals(4, MealTimeResolver.decide(null, Set.of(1, 2), at(17, 29)).getMealType());
    }

    @Test
    void fiveThirtyIsDinner() {
        assertEquals(3, MealTimeResolver.decide(null, Set.of(1, 2), at(17, 30)).getMealType());
    }

    @Test
    void eveningIsDinner() {
        assertEquals(3, MealTimeResolver.decide(null, Set.of(1, 2), at(19, 0)).getMealType());
    }

    @Test
    void lateNightIsSnack() {
        assertEquals(4, MealTimeResolver.decide(null, Set.of(), at(22, 30)).getMealType());
        assertEquals(4, MealTimeResolver.decide(null, Set.of(), at(4, 30)).getMealType());
    }

    @Test
    void explicitMealWinsOverClock() {
        assertEquals(1, MealTimeResolver.decide("早餐吃什么", Set.of(), at(20, 0)).getMealType());
        assertEquals(4, MealTimeResolver.decide("想吃夜宵", Set.of(), at(10, 0)).getMealType());
        assertEquals(2, MealTimeResolver.decide("中午吃点啥", Set.of(), at(8, 0)).getMealType());
        assertEquals(3, MealTimeResolver.decide("晚饭推荐一下", Set.of(), at(8, 0)).getMealType());
    }
}
