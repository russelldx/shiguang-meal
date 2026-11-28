package com.shiguang.service;

import com.shiguang.domain.dto.MealDtos;
import com.shiguang.domain.entity.MealRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 吃饭记录：写入时落商户名、菜品名、口味组合与价格快照，
 * 后续菜品改名或调价不会影响历史统计。
 */
public interface MealService {

    MealDtos.MealVo create(MealDtos.MealReq req);

    MealDtos.MealPageItems list(int page, int size, Integer mealType,
                                LocalDate from, LocalDate to);

    MealDtos.MealVo detail(Long id);

    MealDtos.MealVo update(Long id, MealDtos.MealReq req);

    void delete(Long id);

    List<MealRecord> range(long userId, LocalDateTime from, LocalDateTime to);

    MealDtos.MealVo toVo(MealRecord record);
}
