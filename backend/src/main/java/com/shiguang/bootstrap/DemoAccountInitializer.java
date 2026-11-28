package com.shiguang.bootstrap;

import com.shiguang.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 启动引导：先准备预置账号与默认资料，再让演示数据播种依赖这个账号。
 */
@Component
@Order(1)
@RequiredArgsConstructor
public class DemoAccountInitializer implements ApplicationRunner {

    private final AuthService authService;

    @Override
    public void run(ApplicationArguments args) {
        authService.initDemoAccount();
    }
}
