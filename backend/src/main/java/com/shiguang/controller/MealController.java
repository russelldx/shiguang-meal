package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.MealDtos;
import com.shiguang.service.MealService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Tag(name = "吃饭记录")
@RestController
@RequestMapping("/api/meals")
@RequiredArgsConstructor
public class MealController {

    private final MealService mealService;

    @Operation(summary = "分页查询记录")
    @GetMapping
    public Result<MealDtos.MealPageItems> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Integer mealType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(mealService.list(page, size, mealType, from, to));
    }

    @Operation(summary = "记录详情")
    @GetMapping("/{id}")
    public Result<MealDtos.MealVo> detail(@PathVariable Long id) {
        return Result.ok(mealService.detail(id));
    }

    @Operation(summary = "新增记录（带 clientToken 可幂等重试）")
    @PostMapping
    public Result<MealDtos.MealVo> create(@Valid @RequestBody MealDtos.MealReq req) {
        return Result.ok(mealService.create(req));
    }

    @Operation(summary = "修改记录")
    @PutMapping("/{id}")
    public Result<MealDtos.MealVo> update(@PathVariable Long id,
                                          @Valid @RequestBody MealDtos.MealReq req) {
        return Result.ok(mealService.update(id, req));
    }

    @Operation(summary = "删除记录")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        mealService.delete(id);
        return Result.ok();
    }
}
