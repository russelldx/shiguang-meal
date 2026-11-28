package com.shiguang.service;

import com.shiguang.domain.dto.RecommendDtos;
import com.shiguang.domain.entity.Food;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 推荐引擎：随机、最近、AI 三类入口，以及菜单与菜品卡片转换。
 */
public interface RecommendService {

    RecommendDtos.RandomVo random(Integer mealType);

    RecommendDtos.RecentVo recent(Integer mealType);

    RecommendDtos.AiRecommendVo aiRecommend(RecommendDtos.AiRecommendReq req);

    RecommendDtos.FoodCard cardOf(Food food, LocalDateTime last, String reason);

    int currentMealType();

    List<RecommendDtos.FoodCard> menu(int mealType, int limit);

    String priceText(BigDecimal price);

    static String mealTypeName(Integer type) {
        if (type == null) {
            return "这一餐";
        }
        return switch (type) {
            case 1 -> "早餐";
            case 2 -> "午餐";
            case 3 -> "晚餐";
            case 4 -> "加餐";
            default -> "这一餐";
        };
    }
}
