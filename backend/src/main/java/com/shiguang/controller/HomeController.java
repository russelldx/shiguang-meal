package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.HomeDtos;
import com.shiguang.service.HomeService;
import com.shiguang.service.RankService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "首页")
@RestController
@RequiredArgsConstructor
public class HomeController {

    private final HomeService homeService;
    private final RankService rankService;

    @Operation(summary = "首页聚合数据")
    @GetMapping("/api/home")
    public Result<HomeDtos.HomeVo> home(
            @RequestParam(required = false) Integer mealType) {
        return Result.ok(homeService.home(mealType));
    }

    @Operation(summary = "本周记录榜")
    @GetMapping("/api/rank/week")
    public Result<List<RankService.RankItem>> weekRank(@RequestParam(defaultValue = "10") int limit) {
        return Result.ok(rankService.top(Math.min(Math.max(limit, 1), 20),
                com.shiguang.common.CurrentUser.id()));
    }

    @Operation(summary = "健康检查")
    @GetMapping("/api/health")
    public Result<Map<String, String>> health() {
        return Result.ok(Map.of("status", "UP", "app", "shiguang"));
    }
}
