package com.jay.springbootmall.config;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity // 啟用 @PreAuthorize，用於「只能存取自己的會員資料」等方法層級權限
public class SecurityConfig {

    /**
     * 不需登入即可呼叫的業務 API（唯一來源）。
     * OpenApiConfig 也依這份清單決定 Swagger 是否顯示鎖頭，新增公開 API 時只需改這裡。
     */
    public static final String[] PUBLIC_API_PATHS = {
            "/api/v1/members/register", // 會員註冊
            "/api/v1/members/login",    // 會員登入
            "/api/v1/members/callback", // LINE OAuth 導回（不帶 JWT，改由簽章 state 驗證）
            "/api/v1/products/**",      // 商品搜尋、詳情、分類
            "/api/v1/bot/**"            // LINE Bot 推薦 API
    };

    /**
     * 只給內部服務（例如 Python LINE Bot）呼叫的 API：不使用會員 JWT，
     * 改由 {@link InternalApiKeyFilter} 驗證 X-Internal-Api-Key。
     */
    public static final String[] INTERNAL_API_PATHS = {
            "/api/v1/members/by-line-id" // LINE Bot 依 LINE User ID 查詢會員
    };

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final InternalApiKeyFilter internalApiKeyFilter;
    private final SecurityErrorHandler securityErrorHandler;

    // 注入寫好的過濾器
    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          InternalApiKeyFilter internalApiKeyFilter,
                          SecurityErrorHandler securityErrorHandler) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.internalApiKeyFilter = internalApiKeyFilter;
        this.securityErrorHandler = securityErrorHandler;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 1. 因採用 RESTful API 與 JWT，關閉 CSRF 防護（前後端分離必關）
                .csrf(csrf -> csrf.disable())

                // 2. 設定 Session 機制為無狀態（Stateless）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // 未登入 / token 無效 → 401；角色不足 → 403，回傳格式與 GlobalExceptionHandler 一致
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(securityErrorHandler)
                        .accessDeniedHandler(securityErrorHandler))

                // 3. 網址與調度器權限精準控管
                .authorizeHttpRequests(auth -> auth
                        // 💡 關鍵：允許錯誤調度（DispatcherType.ERROR）與預設錯誤路徑放行
                        // 這能確保 @Valid 驗證失敗或 Service 拋出異常時，能正常轉發並回傳 ExceptionHandler 的內容，而不吃 403
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/error").permitAll()

                        // 🔓 【完全公開放行】清單見 PUBLIC_API_PATHS
                        .requestMatchers(PUBLIC_API_PATHS).permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll() // Swagger 介面

                        // 🔑 【內部 API】由 InternalApiKeyFilter 驗證金鑰，這裡不要求會員登入
                        .requestMatchers(INTERNAL_API_PATHS).permitAll()

                        // 🔐 【管理員後台專屬限制】
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")

                        // 👤 【會員前台】會員或管理員可進入；「只能存取自己的資料」由各方法的 @PreAuthorize 判斷
                        .requestMatchers("/api/v1/members/**").hasAnyRole("MEMBER", "ADMIN")

                        // 🛑 其餘所有請求，通通必須通過驗證
                        .anyRequest().authenticated()
                );

        // 關鍵：把 JwtAuthenticationFilter 加在標準的 UsernamePasswordAuthenticationFilter 之前
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        // 內部 API 金鑰檢查（只攔截 INTERNAL_API_PATHS）
        http.addFilterBefore(internalApiKeyFilter, JwtAuthenticationFilter.class);

        return http.build();
    }


    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
