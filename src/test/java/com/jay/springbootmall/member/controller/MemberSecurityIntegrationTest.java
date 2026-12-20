package com.jay.springbootmall.member.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jay.springbootmall.member.dto.MemberResponse;
import com.jay.springbootmall.member.dto.RegisterRequest;
import com.jay.springbootmall.member.model.Member;
import com.jay.springbootmall.member.repository.MemberRepository;
import com.jay.springbootmall.member.service.MemberService;
import com.jay.springbootmall.util.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 會員模組的安全性整合測試：使用完整的 Spring Security 過濾鏈與真實 JWT，
 * 驗證越權存取、密碼傳遞方式、LINE 綁定 state、內部 API 金鑰與登入失敗狀態碼。
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "internal.api-key=test-internal-key",
        "line.auth.client-id=test-client-id",
        "line.auth.redirect-uri=http://localhost/api/v1/members/callback"
})
class MemberSecurityIntegrationTest {

    private static final String INTERNAL_KEY = "test-internal-key";
    private static final String PASSWORD = "password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private MemberService memberService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JwtUtils jwtUtils;
    @org.springframework.beans.factory.annotation.Value("${jwt.secret}") private String testSecret;

    private MemberResponse alice;
    private MemberResponse bob;
    private String aliceToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        alice = register("alice");
        bob = register("bob");
        aliceToken = bearer(jwtUtils.generateToken(alice.getId(), alice.getEmail(), Set.of("ROLE_MEMBER")));
        // 管理員 token 只帶 ROLE_ADMIN，用來驗證「管理員可存取任何會員」
        adminToken = bearer(jwtUtils.generateToken(-1L, "admin@test.local", Set.of("ROLE_ADMIN")));
    }

    private MemberResponse register(String name) {
        RegisterRequest request = new RegisterRequest();
        request.setEmail(name + "-" + UUID.randomUUID() + "@test.local");
        request.setPassword(PASSWORD);
        return memberService.register(request);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Nested
    @DisplayName("越權存取（IDOR）防護")
    class OwnershipTests {

        @Test
        @DisplayName("會員可以查詢自己的資料")
        void member_canReadOwnProfile() throws Exception {
            mockMvc.perform(get("/api/v1/members/" + alice.getId()).header(HttpHeaders.AUTHORIZATION, aliceToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(alice.getEmail()));
        }

        @Test
        @DisplayName("會員不能查詢別人的資料（403）")
        void member_cannotReadOthersProfile() throws Exception {
            mockMvc.perform(get("/api/v1/members/" + bob.getId()).header(HttpHeaders.AUTHORIZATION, aliceToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message", containsString("權限不足")));
        }

        @Test
        @DisplayName("管理員可以查詢任何會員的資料")
        void admin_canReadAnyProfile() throws Exception {
            mockMvc.perform(get("/api/v1/members/" + bob.getId()).header(HttpHeaders.AUTHORIZATION, adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(bob.getEmail()));
        }

        @Test
        @DisplayName("會員不能修改別人的密碼（403）")
        void member_cannotChangeOthersPassword() throws Exception {
            mockMvc.perform(put("/api/v1/members/" + bob.getId() + "/password")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(passwordBody(PASSWORD, "newPassword456")))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("未登入不能查詢會員資料（401）")
        void anonymous_cannotReadProfile() throws Exception {
            mockMvc.perform(get("/api/v1/members/" + alice.getId()))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("修改密碼改用 JSON body")
    class PasswordTests {

        @Test
        @DisplayName("以 JSON body 修改自己的密碼成功，且新密碼可以登入")
        void changeOwnPassword_withJsonBody_succeeds() throws Exception {
            mockMvc.perform(put("/api/v1/members/" + alice.getId() + "/password")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(passwordBody(PASSWORD, "newPassword456")))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/v1/members/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody(alice.getEmail(), "newPassword456")))
                    .andExpect(status().isOk());
        }

        @Test
        @DisplayName("舊的網址參數寫法不再接受（缺少 body → 400）")
        void changePassword_withQueryParams_isRejected() throws Exception {
            mockMvc.perform(put("/api/v1/members/" + alice.getId() + "/password")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken)
                            .param("oldPassword", PASSWORD)
                            .param("newPassword", "newPassword456"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("新密碼太短（400）")
        void changePassword_tooShort_isRejected() throws Exception {
            mockMvc.perform(put("/api/v1/members/" + alice.getId() + "/password")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(passwordBody(PASSWORD, "short")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("8～64")));
        }
    }

    @Nested
    @DisplayName("登入失敗回 401")
    class LoginTests {

        @Test
        @DisplayName("密碼錯誤回 401")
        void login_wrongPassword_returns401() throws Exception {
            mockMvc.perform(post("/api/v1/members/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody(alice.getEmail(), "wrongPassword")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("登入失敗：帳號或密碼錯誤"));
        }

        @Test
        @DisplayName("帳號不存在也回相同的 401 訊息")
        void login_unknownEmail_returns401() throws Exception {
            mockMvc.perform(post("/api/v1/members/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(loginBody("nobody-" + UUID.randomUUID() + "@test.local", PASSWORD)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("登入失敗：帳號或密碼錯誤"));
        }

        @Test
        @DisplayName("註冊時密碼太短（400）")
        void register_shortPassword_isRejected() throws Exception {
            mockMvc.perform(post("/api/v1/members/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    Map.of("email", "short-" + UUID.randomUUID() + "@test.local", "password", "123"))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("LINE 綁定流程")
    class LineBindingTests {

        @Test
        @DisplayName("舊的 bind-line API 已移除，無法直接指定 LINE ID")
        void bindLineEndpoint_isRemoved() throws Exception {
            mockMvc.perform(post("/api/v1/members/" + alice.getId() + "/bind-line")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken)
                            .param("lineUserId", "U-attacker"))
                    .andExpect(status().is4xxClientError());

            Member reloaded = memberRepository.findById(alice.getId()).orElseThrow();
            assertEquals(null, reloaded.getLineUserId());
        }

        @Test
        @DisplayName("取得授權網址：state 為簽章 token，解析後是本人的 memberId")
        void authorizeUrl_containsSignedStateForSelf() throws Exception {
            String json = mockMvc.perform(get("/api/v1/members/" + alice.getId() + "/line-binding/authorize-url")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authorizeUrl", containsString("https://access.line.me/oauth2/v2.1/authorize")))
                    .andReturn().getResponse().getContentAsString();

            String url = objectMapper.readTree(json).get("authorizeUrl").asText();
            String state = UriComponentsBuilder.fromUriString(url).build().getQueryParams().getFirst("state");
            assertEquals(alice.getId(), jwtUtils.parseLineBindingState(state));
        }

        @Test
        @DisplayName("不能替別人產生綁定網址（403）")
        void authorizeUrl_forOthers_isForbidden() throws Exception {
            mockMvc.perform(get("/api/v1/members/" + bob.getId() + "/line-binding/authorize-url")
                            .header(HttpHeaders.AUTHORIZATION, aliceToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("callback 為公開 API（不帶 JWT 不會 403），但偽造的 state 會被拒絕（400）")
        void callback_isPublic_butRejectsForgedState() throws Exception {
            // 舊做法的攻擊：直接把 state 改成別人的 memberId
            mockMvc.perform(get("/api/v1/members/callback")
                            .param("code", "any-code")
                            .param("state", String.valueOf(bob.getId())))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("綁定連結無效或已過期")));
        }

        @Test
        @DisplayName("callback 不接受登入用的 Access Token 當作 state（400）")
        void callback_rejectsAccessTokenAsState() throws Exception {
            String accessToken = jwtUtils.generateToken(bob.getId(), bob.getEmail(), Set.of("ROLE_MEMBER"));
            mockMvc.perform(get("/api/v1/members/callback")
                            .param("code", "any-code")
                            .param("state", accessToken))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("LINE 綁定 state 不能拿來當作登入憑證（401）")
        void stateToken_cannotBeUsedAsAccessToken() throws Exception {
            String state = jwtUtils.generateLineBindingState(alice.getId());
            mockMvc.perform(get("/api/v1/members/" + alice.getId()).header(HttpHeaders.AUTHORIZATION, bearer(state)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @DisplayName("token 問題回傳明確的錯誤訊息")
    class TokenErrorTests {

        @Test
        @DisplayName("用不同金鑰簽的 token（例如伺服器金鑰變更前拿到的）→ 401，提示重新登入")
        void tokenSignedWithOtherKey_returns401WithReason() throws Exception {
            JwtUtils otherKey = new JwtUtils("another-secret-key-another-secret-key-another-secret-key-0123");
            String foreign = otherKey.generateToken(alice.getId(), alice.getEmail(), Set.of("ROLE_MEMBER"));

            mockMvc.perform(get("/api/v1/members/" + alice.getId()).header(HttpHeaders.AUTHORIZATION, bearer(foreign)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message", containsString("token 無效")));
        }

        @Test
        @DisplayName("過期的 token → 401，提示登入已過期")
        void expiredToken_returns401WithReason() throws Exception {
            String expired = io.jsonwebtoken.Jwts.builder()
                    .subject(alice.getEmail())
                    .claim("memberId", alice.getId())
                    .claim("roles", java.util.List.of("ROLE_MEMBER"))
                    .issuedAt(new java.util.Date(System.currentTimeMillis() - 7_200_000))
                    .expiration(new java.util.Date(System.currentTimeMillis() - 3_600_000))
                    .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(testSecret.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .compact();

            mockMvc.perform(get("/api/v1/members/" + alice.getId()).header(HttpHeaders.AUTHORIZATION, bearer(expired)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message", containsString("已過期")));
        }

        @Test
        @DisplayName("沒帶 token → 401，提示先登入")
        void noToken_returns401WithHint() throws Exception {
            mockMvc.perform(get("/api/v1/admin/products"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message", containsString("尚未登入")));
        }

        @Test
        @DisplayName("已登入但沒有任何角色 → 403，訊息說明是角色不足")
        void tokenWithoutRoles_returns403WithReason() throws Exception {
            String noRoles = bearer(jwtUtils.generateToken(alice.getId(), alice.getEmail(), Set.of()));
            mockMvc.perform(get("/api/v1/members/" + alice.getId()).header(HttpHeaders.AUTHORIZATION, noRoles))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message", containsString("權限不足")));
        }

        @Test
        @DisplayName("一般會員呼叫後台 API → 403，格式與其他錯誤一致")
        void memberCallingAdminApi_returns403() throws Exception {
            mockMvc.perform(get("/api/v1/admin/products").header(HttpHeaders.AUTHORIZATION, aliceToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message", containsString("權限不足")));
        }
    }

    @Nested
    @DisplayName("內部 API 金鑰（LINE Bot 查詢會員）")
    class InternalApiKeyTests {

        private String lineUserId;

        @BeforeEach
        void bindLineId() {
            lineUserId = "U" + UUID.randomUUID().toString().replace("-", "");
            Member member = memberRepository.findById(alice.getId()).orElseThrow();
            member.setLineUserId(lineUserId);
            memberRepository.saveAndFlush(member);
        }

        @Test
        @DisplayName("帶正確金鑰可以查詢（200）")
        void withValidKey_returnsMember() throws Exception {
            mockMvc.perform(get("/api/v1/members/by-line-id")
                            .param("lineUserId", lineUserId)
                            .header("X-Internal-Api-Key", INTERNAL_KEY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(alice.getId()));
        }

        @Test
        @DisplayName("沒帶金鑰（401）")
        void withoutKey_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/members/by-line-id").param("lineUserId", lineUserId))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("金鑰錯誤（401）")
        void withWrongKey_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/members/by-line-id")
                            .param("lineUserId", lineUserId)
                            .header("X-Internal-Api-Key", "wrong-key"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("只帶會員 JWT、沒有金鑰也不行（401）")
        void withMemberJwtOnly_returns401() throws Exception {
            mockMvc.perform(get("/api/v1/members/by-line-id")
                            .param("lineUserId", lineUserId)
                            .header(HttpHeaders.AUTHORIZATION, aliceToken))
                    .andExpect(status().isUnauthorized());
        }
    }

    private String passwordBody(String oldPassword, String newPassword) throws Exception {
        return objectMapper.writeValueAsString(Map.of("oldPassword", oldPassword, "newPassword", newPassword));
    }

    private String loginBody(String email, String password) throws Exception {
        return objectMapper.writeValueAsString(Map.of("email", email, "password", password));
    }
}
