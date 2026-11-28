package com.shiguang.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.shiguang.common.Result;
import com.shiguang.domain.entity.IntentRoute;
import com.shiguang.mapper.IntentRouteMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 意图路由的只读视图，便于演示“路由表提前定义意图”这件事。
 */
@Tag(name = "智能体")
@RestController
@RequestMapping("/api/agent")
@RequiredArgsConstructor
public class AgentController {

    private final IntentRouteMapper routeMapper;

    @Operation(summary = "查看已配置的意图路由")
    @GetMapping("/routes")
    public Result<List<IntentRoute>> routes() {
        return Result.ok(routeMapper.selectList(Wrappers.<IntentRoute>lambdaQuery()
                .orderByDesc(IntentRoute::getPriority)));
    }
}
