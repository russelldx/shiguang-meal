package com.shiguang.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 应用级配置：上传目录、天气、联网搜索与预置账号。
 */
@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String uploadDir = "./uploads";
    private Cors cors = new Cors();
    private Swagger swagger = new Swagger();
    private Weather weather = new Weather();
    private Search search = new Search();
    private Demo demo = new Demo();

    @Data
    public static class Cors {
        private java.util.List<String> allowedOrigins = java.util.List.of(
                "http://localhost:5173", "http://127.0.0.1:5173");
    }

    @Data
    public static class Swagger {
        private boolean enabled = true;
    }

    @Data
    public static class Weather {
        private String province = "四川";
        private String city = "成都";
    }

    @Data
    public static class Search {
        private String baseUrl = "https://api.firecrawl.dev";
        private String firecrawlKey = "";
        private boolean enabled = true;
    }

    @Data
    public static class Demo {
        private String username = "demo";
        private String password = "demo123456";
        private String nickname = "人间值得";
    }
}
