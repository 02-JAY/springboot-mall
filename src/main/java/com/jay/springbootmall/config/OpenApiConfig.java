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

    /** 內部 API 金鑰的認證方式名稱 */
    public static final String INTERNAL_API_KEY_SCHEME = "internalApiKey";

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
                                        .description("請輸入登入成功後取得的 JWT Token（不需輸入 Bearer 字樣）"))
                        .addSecuritySchemes(INTERNAL_API_KEY_SCHEME,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.APIKEY)
                                        .in(SecurityScheme.In.HEADER)
                                        .name(InternalApiKeyFilter.HEADER_NAME)
                                        .description("內部服務（LINE Bot）專用金鑰，對應環境變數 INTERNAL_API_KEY")));
    }

    /**
     * 依 SecurityConfig 的路徑清單自動標示認證方式，所有分組都會套用：
     * <ul>
     *   <li>{@link SecurityConfig#PUBLIC_API_PATHS}：公開，不加鎖頭</li>
     *   <li>{@link SecurityConfig#INTERNAL_API_PATHS}：內部 API 金鑰</li>
     *   <li>其餘：JWT</li>
     * </ul>
     * Swagger 只會對標示了認證方式的 API 附帶對應的憑證，因此這份判斷必須與實際權限一致。
     */
    @Bean
    public GlobalOpenApiCustomizer securityByPathCustomizer() {
        AntPathMatcher matcher = new AntPathMatcher();
        SecurityRequirement jwt = new SecurityRequirement().addList(SECURITY_SCHEME);
        SecurityRequirement internalKey = new SecurityRequirement().addList(INTERNAL_API_KEY_SCHEME);

        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, pathItem) -> {
                if (matchesAny(matcher, SecurityConfig.INTERNAL_API_PATHS, path)) {
                    pathItem.readOperations().forEach(operation -> operation.setSecurity(List.of(internalKey)));
                } else if (!matchesAny(matcher, SecurityConfig.PUBLIC_API_PATHS, path)) {
                    pathItem.readOperations().forEach(operation -> operation.setSecurity(List.of(jwt)));
                }
            });
        };
    }

    private static boolean matchesAny(AntPathMatcher matcher, String[] patterns, String path) {
        return Arrays.stream(patterns).anyMatch(pattern -> matcher.match(pattern, path));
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
