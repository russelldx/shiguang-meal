package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.SettingDtos;
import com.shiguang.service.SettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户设置")
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
public class SettingController {

    private final SettingService settingService;

    @Operation(summary = "读取设置")
    @GetMapping
    public Result<SettingDtos.SettingVo> get() {
        return Result.ok(settingService.get());
    }

    @Operation(summary = "保存设置")
    @PutMapping
    public Result<SettingDtos.SettingVo> update(@Valid @RequestBody SettingDtos.SettingReq req) {
        return Result.ok(settingService.update(req));
    }
}
