package com.shiguang.service;

import com.shiguang.domain.dto.CatalogDtos;
import com.shiguang.domain.entity.Food;
import com.shiguang.domain.entity.FoodOption;
import com.shiguang.domain.entity.Merchant;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 食品库：商户、菜品、选项与字典的读写，并负责按用户做可见性校验。
 */
public interface CatalogService {

    List<CatalogDtos.MerchantVo> merchants(String type);

    Long createMerchant(CatalogDtos.MerchantReq req);

    void updateMerchant(Long id, CatalogDtos.MerchantReq req);

    void deleteMerchant(Long id);

    List<CatalogDtos.FoodVo> foods(Integer mealType, String kind, Long merchantId, String keyword);

    CatalogDtos.FoodVo food(Long id);

    Long createFood(CatalogDtos.FoodReq req);

    void updateFood(Long id, CatalogDtos.FoodReq req);

    void deleteFood(Long id);

    List<CatalogDtos.DictVo> dicts(String kind);

    Long createDict(CatalogDtos.DictReq req);

    void deleteDict(Long id);

    Food requireVisibleFood(Long id, long userId);

    Merchant requireMerchant(Long id, long userId);

    List<Food> allVisibleFoods(long userId);

    List<FoodOption> optionsOfFoods(List<Long> foodIds);

    Map<Long, List<FoodOption>> optionsGrouped(List<Long> foodIds);

    List<FoodOption> requireOptions(List<Long> optionIds, Long foodId);

    String optionSummary(List<FoodOption> options);

    BigDecimal optionPriceDelta(List<FoodOption> options);

    List<CatalogDtos.FoodVo> toFoodVos(List<Food> foods, long userId);
}
