package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.CatalogDtos;
import com.shiguang.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "食品库")
@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    @Operation(summary = "商户列表")
    @GetMapping("/merchants")
    public Result<List<CatalogDtos.MerchantVo>> merchants(@RequestParam(required = false) String type) {
        return Result.ok(catalogService.merchants(type));
    }

    @Operation(summary = "新增商户")
    @PostMapping("/merchants")
    public Result<Long> createMerchant(@Valid @RequestBody CatalogDtos.MerchantReq req) {
        return Result.ok(catalogService.createMerchant(req));
    }

    @Operation(summary = "修改商户")
    @PutMapping("/merchants/{id}")
    public Result<Void> updateMerchant(@PathVariable Long id,
                                       @Valid @RequestBody CatalogDtos.MerchantReq req) {
        catalogService.updateMerchant(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除商户")
    @DeleteMapping("/merchants/{id}")
    public Result<Void> deleteMerchant(@PathVariable Long id) {
        catalogService.deleteMerchant(id);
        return Result.ok();
    }

    @Operation(summary = "菜品列表，可按餐次/类型/商户/关键词过滤")
    @GetMapping("/foods")
    public Result<List<CatalogDtos.FoodVo>> foods(@RequestParam(required = false) Integer mealType,
                                                  @RequestParam(required = false) String kind,
                                                  @RequestParam(required = false) Long merchantId,
                                                  @RequestParam(required = false) String keyword) {
        return Result.ok(catalogService.foods(mealType, kind, merchantId, keyword));
    }

    @Operation(summary = "菜品详情")
    @GetMapping("/foods/{id}")
    public Result<CatalogDtos.FoodVo> food(@PathVariable Long id) {
        return Result.ok(catalogService.food(id));
    }

    @Operation(summary = "新增菜品（可带口味/组合）")
    @PostMapping("/foods")
    public Result<Long> createFood(@Valid @RequestBody CatalogDtos.FoodReq req) {
        return Result.ok(catalogService.createFood(req));
    }

    @Operation(summary = "修改菜品")
    @PutMapping("/foods/{id}")
    public Result<Void> updateFood(@PathVariable Long id, @Valid @RequestBody CatalogDtos.FoodReq req) {
        catalogService.updateFood(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除菜品")
    @DeleteMapping("/foods/{id}")
    public Result<Void> deleteFood(@PathVariable Long id) {
        catalogService.deleteFood(id);
        return Result.ok();
    }

    @Operation(summary = "字典列表")
    @GetMapping("/dicts")
    public Result<List<CatalogDtos.DictVo>> dicts(@RequestParam(required = false) String kind) {
        return Result.ok(catalogService.dicts(kind));
    }

    @Operation(summary = "新增字典项")
    @PostMapping("/dicts")
    public Result<Long> createDict(@Valid @RequestBody CatalogDtos.DictReq req) {
        return Result.ok(catalogService.createDict(req));
    }

    @Operation(summary = "删除字典项")
    @DeleteMapping("/dicts/{id}")
    public Result<Void> deleteDict(@PathVariable Long id) {
        catalogService.deleteDict(id);
        return Result.ok();
    }
}
