package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.StatsDtos;
import com.shiguang.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;

@Tag(name = "统计")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "统计聚合：概览、每日、排行、餐次分布")
    @GetMapping
    public Result<StatsDtos.StatsVo> stats(
            @RequestParam(defaultValue = "week") String preset,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.ok(statsService.stats(preset, from, to));
    }

    @Operation(summary = "单日明细")
    @GetMapping("/day/{date}")
    public Result<Map<String, Object>> day(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(statsService.day(date));
    }

    @Operation(summary = "导出 xlsx（更早日期可用）")
    @GetMapping("/export")
    public void export(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        statsService.export(from, to, response);
    }

    @Operation(summary = "最早记录日期（数据保留范围参考）")
    @GetMapping("/earliest")
    public Result<Map<String, Object>> earliest() {
        return Result.ok(Map.of("earliest", statsService.earliestDay() == null
                ? "" : statsService.earliestDay().toString()));
    }
}
