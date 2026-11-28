package com.shiguang.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.shiguang.common.Result;
import com.shiguang.domain.dto.AuthDtos;
import com.shiguang.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "注册并登录")
    @PostMapping("/register")
    public Result<AuthDtos.AuthVo> register(@Valid @RequestBody AuthDtos.RegisterReq req) {
        return Result.ok(authService.register(req));
    }

    @Operation(summary = "账号密码登录")
    @PostMapping("/login")
    public Result<AuthDtos.AuthVo> login(@Valid @RequestBody AuthDtos.LoginReq req) {
        return Result.ok(authService.login(req));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout() {
        StpUtil.logout();
        return Result.ok();
    }

    @Operation(summary = "当前用户")
    @GetMapping("/me")
    public Result<AuthDtos.UserVo> me() {
        return Result.ok(authService.me());
    }
}
