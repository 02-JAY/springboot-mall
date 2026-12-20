package com.jay.springbootmall.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.AntPathMatcher;

import java.util.Arrays;
import java.util.List;

/**
 * Swagger（OpenAPI）共用設定。
 * <p>
 * 1. 鎖頭依 {@link SecurityConfig#PUBLIC_API_PATHS} 自動判斷：公開 API 不顯示鎖頭，
 *    需要登入的 API 才顯示，且與實際權限設定共用同一份清單，不會不同步。
 * 2. 提供「全部 API」分組；各模組（product / member / coupon）在自己的 config 套件中
 *    宣告 {@link GroupedOpenApi}，Swagger 右上角即可用下拉選單切換。
 */
@Configuration
public class OpenApiConfig {

    /** JWT 認證方式名稱，供各 Controller 的 @SecurityRequirement 引用 */
    public static final String SECURITY_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Springboot Mall API")
                        .description("""
                                本機測試流程：
                                1. 呼叫「會員登入」取得 token
                                2. 點右上角 Authorize 貼上 token（不需輸入 Bearer）
                                3. 有鎖頭的 API 即可呼叫；token 會保留到過期或登出為止
                                """)
                        .version("v1"))
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME,
                                new SecurityScheme()
                                        .name(SECURITY_SCHEME)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                                        .description("請輸入登入成功後取得的 JWT Token（不需輸入 Bearer 字樣）")));
    }

    /**
     * 依 {@link SecurityConfig#PUBLIC_API_PATHS} 自動標示鎖頭：公開路徑不加，其餘 API 一律加上。
     * Swagger 只會對有鎖頭的 API 附帶 Authorize 的 token，因此這份判斷必須與實際權限一致。
     * 使用 GlobalOpenApiCustomizer，所有分組都會套用。
     */
    @Bean
    public GlobalOpenApiCustomizer securityByPathCustomizer() {
        AntPathMatcher matcher = new AntPathMatcher();
        SecurityRequirement requirement = new SecurityRequirement().addList(SECURITY_SCHEME);

        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, pathItem) -> {
                boolean isPublic = Arrays.stream(SecurityConfig.PUBLIC_API_PATHS)
                        .anyMatch(pattern -> matcher.match(pattern, path));
                if (!isPublic) {
                    pathItem.readOperations().forEach(operation -> operation.setSecurity(List.of(requirement)));
                }
            });
        };
    }

    /** 預設分組：列出所有 API */
    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder()
                .group("0-全部 API")
                .pathsToMatch("/api/**")
                .build();
    }
}
