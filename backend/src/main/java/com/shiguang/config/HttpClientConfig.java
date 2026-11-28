package com.shiguang.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 外部 HTTP 客户端：天气与搜索接口的超时控制，避免拖慢请求。
 */
@Configuration
public class HttpClientConfig {

    @Bean("externalRestClient")
    public RestClient externalRestClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(12000);
        return RestClient.builder().requestFactory(factory).build();
    }
}
