package com.shiguang.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger 文档：声明 satoken 请求头，登录后在右上角 Authorize 填入令牌即可调试。
 */
@Configuration
public class OpenApiConfig {

    private static final String SCHEME = "satoken";

    @Bean
    public OpenAPI shiguangOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("食光 · 吃饭助手 API")
                        .version("2.0")
                        .description("记录吃过什么、推荐吃什么、能吃什么。"))
                .components(new Components().addSecuritySchemes(SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("satoken")))
                .addSecurityItem(new SecurityRequirement().addList(SCHEME));
    }
}
