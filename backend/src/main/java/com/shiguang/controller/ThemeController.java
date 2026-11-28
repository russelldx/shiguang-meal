package com.shiguang.controller;

import com.shiguang.common.Result;
import com.shiguang.domain.dto.ThemeDtos;
import com.shiguang.service.ThemeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@Tag(name = "主题与外观")
@RestController
@RequestMapping("/api/theme")
@RequiredArgsConstructor
public class ThemeController {

    private final ThemeService themeService;

    @Operation(summary = "读取当前主题")
    @GetMapping
    public Result<ThemeDtos.ThemeVo> get() {
        return Result.ok(themeService.get());
    }

    @Operation(summary = "保存主题")
    @PutMapping
    public Result<ThemeDtos.ThemeVo> update(@Valid @RequestBody ThemeDtos.ThemeReq req) {
        return Result.ok(themeService.update(req));
    }

    @Operation(summary = "上传背景图")
    @PostMapping(value = "/background", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<Map<String, String>> uploadBackground(@RequestParam("file") MultipartFile file) {
        return Result.ok(Map.of("url", themeService.uploadBackground(file)));
    }
}
