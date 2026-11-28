package com.shiguang.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.common.BizException;
import com.shiguang.common.CurrentUser;
import com.shiguang.domain.dto.CatalogDtos;
import com.shiguang.domain.entity.DictItem;
import com.shiguang.domain.entity.Food;
import com.shiguang.domain.entity.FoodOption;
import com.shiguang.domain.entity.Merchant;
import com.shiguang.mapper.DictItemMapper;
import com.shiguang.mapper.FoodMapper;
import com.shiguang.mapper.FoodOptionMapper;
import com.shiguang.mapper.MerchantMapper;
import com.shiguang.service.CatalogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 食品库：系统预置数据（owner_id=0）全局可见，用户自建数据只对自己可见。
 */
@Service
@RequiredArgsConstructor
public class CatalogServiceImpl implements CatalogService {

    private final MerchantMapper merchantMapper;
    private final FoodMapper foodMapper;
    private final FoodOptionMapper optionMapper;
    private final DictItemMapper dictMapper;

    @Override
    public List<CatalogDtos.MerchantVo> merchants(String type) {
        long userId = CurrentUser.id();
        var query = Wrappers.<Merchant>lambdaQuery()
                .and(w -> w.eq(Merchant::getOwnerId, 0).or().eq(Merchant::getOwnerId, userId))
                .eq(Merchant::getEnabled, 1);
        if (StringUtils.hasText(type)) {
            query.eq(Merchant::getType, type);
        }
        query.orderByAsc(Merchant::getOwnerId).orderByAsc(Merchant::getId);
        return merchantMapper.selectList(query).stream()
                .map(m -> new CatalogDtos.MerchantVo(m.getId(), m.getName(), m.getType(),
                        m.getLocation(), m.getNote(), m.getOwnerId() != null && m.getOwnerId() == userId))
                .toList();
    }

    @Override
    @Transactional
    public Long createMerchant(CatalogDtos.MerchantReq req) {
        Merchant merchant = new Merchant();
        merchant.setOwnerId(CurrentUser.id());
        apply(merchant, req);
        merchant.setEnabled(1);
        merchantMapper.insert(merchant);
        return merchant.getId();
    }

    @Override
    @Transactional
    public void updateMerchant(Long id, CatalogDtos.MerchantReq req) {
        Merchant merchant = requireOwnedMerchant(id);
        apply(merchant, req);
        merchantMapper.updateById(merchant);
    }

    @Override
    @Transactional
    public void deleteMerchant(Long id) {
        requireOwnedMerchant(id);
        long foods = foodMapper.selectCount(Wrappers.<Food>lambdaQuery()
                .eq(Food::getMerchantId, id));
        if (foods > 0) {
            throw new BizException("该商户下还有菜品，请先处理菜品");
        }
        merchantMapper.deleteById(id);
    }

    @Override
    public List<CatalogDtos.FoodVo> foods(Integer mealType, String kind, Long merchantId, String keyword) {
        long userId = CurrentUser.id();
        List<Food> foods;
        if (mealType != null && (kind == null || kind.isBlank()) && merchantId == null
                && !StringUtils.hasText(keyword)) {
            foods = foodMapper.selectByMealType(mealType).stream()
                    .filter(f -> visible(f, userId))
                    .toList();
        } else {
            var query = Wrappers.<Food>lambdaQuery()
                    .and(w -> w.eq(Food::getOwnerId, 0).or().eq(Food::getOwnerId, userId))
                    .eq(Food::getEnabled, 1);
            if (mealType != null) {
                query.apply("FIND_IN_SET({0}, meal_types) > 0", mealType);
            }
            if (StringUtils.hasText(kind)) {
                query.eq(Food::getKind, kind);
            }
            if (merchantId != null) {
                query.eq(Food::getMerchantId, merchantId);
            }
            if (StringUtils.hasText(keyword)) {
                query.and(w -> w.like(Food::getName, keyword).or().like(Food::getTags, keyword));
            }
            query.orderByAsc(Food::getMerchantId).orderByAsc(Food::getId);
            foods = foodMapper.selectList(query);
        }
        return toFoodVos(foods, userId);
    }

    @Override
    public CatalogDtos.FoodVo food(Long id) {
        long userId = CurrentUser.id();
        Food food = requireVisibleFood(id, userId);
        return toFoodVos(List.of(food), userId).get(0);
    }

    @Override
    @Transactional
    public Long createFood(CatalogDtos.FoodReq req) {
        long userId = CurrentUser.id();
        Merchant merchant = merchantMapper.selectById(req.getMerchantId());
        if (merchant == null) {
            throw BizException.notFound("商户不存在");
        }
        if (!visibleOwner(merchant.getOwnerId(), userId)) {
            throw BizException.forbidden("没有权限在该商户下添加菜品");
        }
        Food food = new Food();
        food.setOwnerId(userId);
        apply(food, req);
        food.setEnabled(1);
        foodMapper.insert(food);
        saveOptions(food.getId(), req.getOptions());
        return food.getId();
    }

    @Override
    @Transactional
    public void updateFood(Long id, CatalogDtos.FoodReq req) {
        long userId = CurrentUser.id();
        Food food = requireVisibleFood(id, userId);
        if (!visibleOwner(food.getOwnerId(), userId)) {
            throw BizException.forbidden("只能修改自己添加的菜品");
        }
        apply(food, req);
        foodMapper.updateById(food);
        optionMapper.delete(Wrappers.<FoodOption>lambdaQuery().eq(FoodOption::getFoodId, id));
        saveOptions(id, req.getOptions());
    }

    @Override
    @Transactional
    public void deleteFood(Long id) {
        long userId = CurrentUser.id();
        Food food = requireVisibleFood(id, userId);
        if (!visibleOwner(food.getOwnerId(), userId)) {
            throw BizException.forbidden("只能删除自己添加的菜品");
        }
        foodMapper.deleteById(id);
        optionMapper.delete(Wrappers.<FoodOption>lambdaQuery().eq(FoodOption::getFoodId, id));
    }

    @Override
    public List<CatalogDtos.DictVo> dicts(String kind) {
        long userId = CurrentUser.id();
        var query = Wrappers.<DictItem>lambdaQuery()
                .and(w -> w.eq(DictItem::getOwnerId, 0).or().eq(DictItem::getOwnerId, userId));
        if (StringUtils.hasText(kind)) {
            query.eq(DictItem::getKind, kind);
        }
        query.orderByAsc(DictItem::getKind).orderByAsc(DictItem::getSortNo);
        return dictMapper.selectList(query).stream()
                .map(d -> new CatalogDtos.DictVo(d.getId(), d.getKind(), d.getLabel(),
                        d.getSortNo(), d.getOwnerId() != null && d.getOwnerId() == userId))
                .toList();
    }

    @Override
    @Transactional
    public Long createDict(CatalogDtos.DictReq req) {
        long userId = CurrentUser.id();
        long dup = dictMapper.selectCount(Wrappers.<DictItem>lambdaQuery()
                .eq(DictItem::getOwnerId, userId)
                .eq(DictItem::getKind, req.getKind())
                .eq(DictItem::getLabel, req.getLabel()));
        if (dup > 0) {
            throw new BizException("这个字典值已经存在");
        }
        DictItem item = new DictItem();
        item.setOwnerId(userId);
        item.setKind(req.getKind());
        item.setLabel(req.getLabel());
        item.setSortNo(100);
        dictMapper.insert(item);
        return item.getId();
    }

    @Override
    @Transactional
    public void deleteDict(Long id) {
        DictItem item = dictMapper.selectById(id);
        if (item == null) {
            throw BizException.notFound("字典项不存在");
        }
        if (item.getOwnerId() == null || item.getOwnerId() != CurrentUser.id()) {
            throw BizException.forbidden("只能删除自己添加的字典");
        }
        dictMapper.deleteById(id);
    }

    // ---------- 供其它服务复用的查询 ----------

    @Override
    public Food requireVisibleFood(Long id, long userId) {
        Food food = foodMapper.selectById(id);
        if (food == null || !visible(food, userId)) {
            throw BizException.notFound("菜品不存在");
        }
        return food;
    }

    @Override
    public Merchant requireMerchant(Long id, long userId) {
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null || !visibleOwner(merchant.getOwnerId(), userId)) {
            throw BizException.notFound("商户不存在");
        }
        return merchant;
    }

    @Override
    public List<Food> allVisibleFoods(long userId) {
        return foodMapper.selectList(Wrappers.<Food>lambdaQuery()
                .and(w -> w.eq(Food::getOwnerId, 0).or().eq(Food::getOwnerId, userId))
                .eq(Food::getEnabled, 1)
                .orderByAsc(Food::getId));
    }

    @Override
    public List<FoodOption> optionsOfFoods(List<Long> foodIds) {
        if (foodIds.isEmpty()) {
            return List.of();
        }
        return optionMapper.selectList(Wrappers.<FoodOption>lambdaQuery()
                .in(FoodOption::getFoodId, foodIds)
                .orderByAsc(FoodOption::getSortNo));
    }

    @Override
    public Map<Long, List<FoodOption>> optionsGrouped(List<Long> foodIds) {
        Map<Long, List<FoodOption>> grouped = new HashMap<>();
        for (FoodOption option : optionsOfFoods(foodIds)) {
            grouped.computeIfAbsent(option.getFoodId(), k -> new ArrayList<>()).add(option);
        }
        return grouped;
    }

    @Override
    public List<FoodOption> requireOptions(List<Long> optionIds, Long foodId) {
        if (optionIds == null || optionIds.isEmpty()) {
            return List.of();
        }
        List<FoodOption> options = optionMapper.selectBatchIds(optionIds);
        if (options.size() != optionIds.size()) {
            throw new BizException("部分口味/组合不存在");
        }
        for (FoodOption option : options) {
            if (!option.getFoodId().equals(foodId)) {
                throw new BizException("口味与菜品不匹配");
            }
        }
        return options;
    }

    @Override
    public String optionSummary(List<FoodOption> options) {
        if (options.isEmpty()) {
            return null;
        }
        return options.stream()
                .map(FoodOption::getName)
                .collect(Collectors.joining(" + "));
    }

    @Override
    public BigDecimal optionPriceDelta(List<FoodOption> options) {
        return options.stream()
                .map(o -> o.getPriceDelta() == null ? BigDecimal.ZERO : o.getPriceDelta())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public List<CatalogDtos.FoodVo> toFoodVos(List<Food> foods, long userId) {
        List<Long> ids = foods.stream().map(Food::getId).toList();
        Map<Long, List<FoodOption>> options = optionsGrouped(ids);
        Map<Long, String> merchantNames = merchantNames(foods);
        return foods.stream().map(f -> new CatalogDtos.FoodVo(f.getId(), f.getMerchantId(),
                        merchantNames.get(f.getMerchantId()), f.getOwnerId() != null && f.getOwnerId() == userId,
                        f.getName(), f.getKind(), parseMealTypes(f.getMealTypes()), f.getBasePrice(),
                        f.getTags(), f.getDescription(),
                        options.getOrDefault(f.getId(), List.of()).stream()
                                .map(o -> new CatalogDtos.OptionVo(o.getId(), o.getKind(), o.getName(),
                                        o.getPriceDelta(), o.getSortNo()))
                                .toList()))
                .toList();
    }

    private Map<Long, String> merchantNames(List<Food> foods) {
        List<Long> ids = foods.stream().map(Food::getMerchantId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return merchantMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getName));
    }

    private void apply(Merchant merchant, CatalogDtos.MerchantReq req) {
        merchant.setName(req.getName());
        merchant.setType(req.getType());
        merchant.setLocation(req.getLocation());
        merchant.setNote(req.getNote());
    }

    private void apply(Food food, CatalogDtos.FoodReq req) {
        food.setMerchantId(req.getMerchantId());
        food.setName(req.getName());
        food.setKind(req.getKind());
        food.setMealTypes(req.getMealTypes().stream().distinct().sorted()
                .map(String::valueOf).collect(Collectors.joining(",")));
        food.setBasePrice(req.getBasePrice());
        food.setTags(req.getTags());
        food.setDescription(req.getDescription());
    }

    private void saveOptions(Long foodId, List<CatalogDtos.OptionReq> options) {
        if (options == null) {
            return;
        }
        int sort = 0;
        for (CatalogDtos.OptionReq req : options) {
            FoodOption option = new FoodOption();
            option.setFoodId(foodId);
            option.setKind(req.getKind());
            option.setName(req.getName());
            option.setPriceDelta(req.getPriceDelta() == null ? BigDecimal.ZERO : req.getPriceDelta());
            option.setSortNo(req.getSortNo() == null ? sort : req.getSortNo());
            optionMapper.insert(option);
            sort++;
        }
    }

    private Merchant requireOwnedMerchant(Long id) {
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) {
            throw BizException.notFound("商户不存在");
        }
        if (merchant.getOwnerId() == null || merchant.getOwnerId() != CurrentUser.id()) {
            throw BizException.forbidden("只能修改自己添加的商户");
        }
        return merchant;
    }

    private boolean visible(Food food, long userId) {
        return visibleOwner(food.getOwnerId(), userId);
    }

    private boolean visibleOwner(Long ownerId, long userId) {
        return ownerId != null && (ownerId == 0 || ownerId == userId);
    }

    private List<Integer> parseMealTypes(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::valueOf)
                .sorted(Comparator.naturalOrder())
                .toList();
    }
}
