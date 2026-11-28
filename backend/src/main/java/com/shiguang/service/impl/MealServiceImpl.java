package com.shiguang.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.shiguang.common.BizException;
import com.shiguang.common.CurrentUser;
import com.shiguang.domain.dto.MealDtos;
import com.shiguang.domain.entity.Food;
import com.shiguang.domain.entity.FoodOption;
import com.shiguang.domain.entity.MealRecord;
import com.shiguang.domain.entity.Merchant;
import com.shiguang.mapper.MealRecordMapper;
import com.shiguang.service.CatalogService;
import com.shiguang.service.MealService;
import com.shiguang.service.RankService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 吃饭记录：写入时落商户名、菜品名、口味组合与价格快照，
 * 后续菜品改名或调价不会影响历史统计。
 */
@Service
@RequiredArgsConstructor
public class MealServiceImpl implements MealService {

    private final MealRecordMapper mealMapper;
    private final CatalogService catalogService;
    private final RankService rankService;

    @Override
    @Transactional
    public MealDtos.MealVo create(MealDtos.MealReq req) {
        long userId = CurrentUser.id();
        if (StringUtils.hasText(req.getClientToken())) {
            MealRecord existing = mealMapper.selectOne(Wrappers.<MealRecord>lambdaQuery()
                    .eq(MealRecord::getUserId, userId)
                    .eq(MealRecord::getClientToken, req.getClientToken()));
            if (existing != null) {
                return toVo(existing);
            }
        }

        MealRecord record = new MealRecord();
        record.setUserId(userId);
        record.setMealType(req.getMealType());
        record.setRating(req.getRating());
        record.setNote(req.getNote());
        record.setClientToken(req.getClientToken());
        record.setEatenAt(normalizeTime(req.getEatenAt()));

        BigDecimal amount = req.getAmount();
        if (req.getFoodId() != null) {
            Food food = catalogService.requireVisibleFood(req.getFoodId(), userId);
            List<FoodOption> options = catalogService.requireOptions(req.getOptionIds(), food.getId());
            Merchant merchant = catalogService.requireMerchant(food.getMerchantId(), userId);
            record.setFoodId(food.getId());
            record.setFoodName(food.getName());
            record.setFoodKind(food.getKind());
            record.setMerchantId(merchant.getId());
            record.setMerchantName(merchant.getName());
            record.setOptionSummary(catalogService.optionSummary(options));
            if (amount == null) {
                amount = food.getBasePrice().add(catalogService.optionPriceDelta(options));
            }
        } else if (req.getMerchantId() != null) {
            Merchant merchant = catalogService.requireMerchant(req.getMerchantId(), userId);
            record.setMerchantId(merchant.getId());
            record.setMerchantName(merchant.getName());
            record.setFoodName(requiredName(req.getFoodName(), "请填写菜品名"));
            record.setFoodKind("SINGLE");
        } else {
            record.setMerchantName(requiredName(req.getMerchantName(), "请填写商户名"));
            record.setFoodName(requiredName(req.getFoodName(), "请填写菜品名"));
            record.setFoodKind("SINGLE");
        }
        record.setAmount(amount == null ? BigDecimal.ZERO : amount);
        mealMapper.insert(record);
        rankService.onMealCreated(record);
        return toVo(record);
    }

    @Override
    public MealDtos.MealPageItems list(int page, int size, Integer mealType,
                                       LocalDate from, LocalDate to) {
        long userId = CurrentUser.id();
        Page<MealRecord> pager = Page.of(Math.max(page, 1), Math.min(Math.max(size, 1), 50));
        var query = Wrappers.<MealRecord>lambdaQuery()
                .eq(MealRecord::getUserId, userId)
                .eq(mealType != null, MealRecord::getMealType, mealType)
                .ge(from != null, MealRecord::getEatenAt, from == null ? null : from.atStartOfDay())
                .lt(to != null, MealRecord::getEatenAt, to == null ? null : to.plusDays(1).atStartOfDay())
                .orderByDesc(MealRecord::getEatenAt)
                .orderByDesc(MealRecord::getId);
        IPage<MealRecord> result = mealMapper.selectPage(pager, query);
        return new MealDtos.MealPageItems(result.getRecords().stream().map(this::toVo).toList(),
                result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
    }

    @Override
    public MealDtos.MealVo detail(Long id) {
        return toVo(requireOwned(id));
    }

    @Override
    @Transactional
    public MealDtos.MealVo update(Long id, MealDtos.MealReq req) {
        MealRecord record = requireOwned(id);
        if (req.getMealType() != null) {
            record.setMealType(req.getMealType());
        }
        if (req.getAmount() != null) {
            record.setAmount(req.getAmount());
        }
        if (req.getRating() != null) {
            record.setRating(req.getRating());
        }
        if (req.getNote() != null) {
            record.setNote(req.getNote());
        }
        if (req.getEatenAt() != null) {
            record.setEatenAt(normalizeTime(req.getEatenAt()));
        }
        mealMapper.updateById(record);
        return toVo(record);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        MealRecord record = requireOwned(id);
        mealMapper.deleteById(id);
        rankService.onMealDeleted(record);
    }

    @Override
    public List<MealRecord> range(long userId, LocalDateTime from, LocalDateTime to) {
        return mealMapper.selectRange(userId, from, to);
    }

    private MealRecord requireOwned(Long id) {
        MealRecord record = mealMapper.selectById(id);
        if (record == null || !record.getUserId().equals(CurrentUser.id())) {
            throw BizException.notFound("记录不存在");
        }
        return record;
    }

    private LocalDateTime normalizeTime(LocalDateTime eatenAt) {
        if (eatenAt == null) {
            return LocalDateTime.now();
        }
        if (eatenAt.isAfter(LocalDateTime.now().plusHours(1))) {
            throw new BizException("用餐时间不能晚于当前时间");
        }
        return eatenAt;
    }

    private String requiredName(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException(message);
        }
        return value.trim();
    }

    @Override
    public MealDtos.MealVo toVo(MealRecord r) {
        return new MealDtos.MealVo(r.getId(), r.getMerchantId(), r.getMerchantName(), r.getFoodId(),
                r.getFoodName(), r.getFoodKind(), r.getOptionSummary(), r.getMealType(), r.getAmount(),
                r.getRating(), r.getNote(), r.getEatenAt(), r.getCreatedAt());
    }
}
