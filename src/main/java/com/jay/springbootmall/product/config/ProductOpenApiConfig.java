package com.jay.springbootmall.product.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 商品模組的 Swagger 分組：前台查詢、後台管理、LINE Bot 推薦。
 * 放在模組自己的套件內，新增或移除模組時不需修改共用的 OpenApiConfig。
 */
@Configuration
public class ProductOpenApiConfig {

    @Bean
    public GroupedOpenApi productApi() {
        return GroupedOpenApi.builder()
                .group("1-商品")
                .pathsToMatch("/api/v1/products/**", "/api/v1/admin/products/**", "/api/v1/bot/products/**")
                .build();
    }
}
