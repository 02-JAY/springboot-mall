package com.jay.springbootmall.member.dev;

import io.swagger.v3.oas.models.media.Schema;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 開發環境專用：把 Swagger「會員登入」的範例值換成 dev 測試管理員帳號，
 * 打開 Swagger → 會員登入 → Try it out → Execute，即可直接取得管理員 token。
 * <p>
 * 只在 {@code dev} profile 啟用；密碼來自本機設定檔，不會出現在程式碼或正式環境的文件中。
 */
@Configuration
@Profile("dev")
public class MemberDevOpenApiConfig {

    @Bean
    public GlobalOpenApiCustomizer devLoginExampleCustomizer(DevAccountProperties devAccounts) {
        return openApi -> {
            DevAccountProperties.Account admin = devAccounts.getAdmin();
            if (admin.getPassword() == null || admin.getPassword().isBlank()
                    || openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            Schema<?> loginSchema = openApi.getComponents().getSchemas().get("LoginRequest");
            if (loginSchema != null) {
                Map<String, String> example = new LinkedHashMap<>();
                example.put("email", admin.getEmail());
                example.put("password", admin.getPassword());
                loginSchema.setExample(example);
            }
        };
    }
}
