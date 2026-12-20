package com.jay.springbootmall.member.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 會員模組的 Swagger 分組：前台會員功能（註冊、登入、個人資料、LINE 綁定）與後台會員管理。
 */
@Configuration
public class MemberOpenApiConfig {

    @Bean
    public GroupedOpenApi memberApi() {
        return GroupedOpenApi.builder()
                .group("2-會員")
                .pathsToMatch("/api/v1/members/**", "/api/v1/admin/members/**")
                .build();
    }
}
