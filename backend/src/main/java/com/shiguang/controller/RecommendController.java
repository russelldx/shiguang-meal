package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.RecommendDtos;
import com.shiguang.service.RecommendService;
import com.shiguang.service.TasteAnalyst;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "推荐")
@RestController
@RequestMapping("/api/recommend")
@RequiredArgsConstructor
public class RecommendController {

    private final RecommendService recommendService;
    private final TasteAnalyst tasteAnalyst;

    @Operation(summary = "随机推荐（按餐次）")
    @GetMapping("/random")
    public Result<RecommendDtos.RandomVo> random(@RequestParam(required = false) Integer mealType) {
        return Result.ok(recommendService.random(mealType == null
                ? recommendService.currentMealType() : mealType));
    }

    @Operation(summary = "最近吃过")
    @GetMapping("/recent")
    public Result<RecommendDtos.RecentVo> recent(@RequestParam(required = false) Integer mealType) {
        return Result.ok(recommendService.recent(mealType == null
                ? recommendService.currentMealType() : mealType));
    }

    @Operation(summary = "口味聚类画像")
    @GetMapping("/taste")
    public Result<RecommendDtos.TasteProfileVo> taste() {
        return Result.ok(tasteAnalyst.profile(com.shiguang.common.CurrentUser.id()));
    }

    @Operation(summary = "AI 普通推荐（可结合天气、心情、预算）")
    @PostMapping("/ai")
    public Result<RecommendDtos.AiRecommendVo> ai(@Valid @RequestBody RecommendDtos.AiRecommendReq req) {
        return Result.ok(recommendService.aiRecommend(req));
    }
}
