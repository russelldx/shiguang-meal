package com.shiguang;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.shiguang.mapper")
@ConfigurationPropertiesScan
@EnableCaching
@EnableScheduling
public class ShiguangApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShiguangApplication.class, args);
    }
}
