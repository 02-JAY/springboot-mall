package com.jay.springbootmall.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Set;
import java.util.UUID;

@Component
public class JwtUtils {

    // 實務上放在 application.properties
    private final SecretKey SECRET_KEY;
    // Token 有效時間設定為 24 小時
    private final long EXPIRATION_TIME = 24 * 60 * 60 * 1000;

    // 非登入用途的 token 以 purpose claim 區分
    private static final String PURPOSE_CLAIM = "purpose";
    private static final String LINE_BINDING_PURPOSE = "line-binding";
    // LINE 綁定 state 有效時間：10 分鐘
    private static final long LINE_BINDING_STATE_EXPIRATION = 10 * 60 * 1000;

    // 💡 透過建構子注入 properties 中的 jwt.secret 設定
    public JwtUtils(@Value("${jwt.secret}") String secretKeyString) {
        this.SECRET_KEY = Keys.hmacShaKeyFor(secretKeyString.getBytes(StandardCharsets.UTF_8));
    }


    /**
     * 生成 JWT Token
     */
    public String generateToken(Long memberId, String email, Set<String> roles) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + EXPIRATION_TIME);

        return Jwts.builder()
                .subject(email) // 把 email 當作 subject
                .claim("memberId", memberId) // 夾帶會員 ID
                .claim("roles", roles)       // 夾帶角色權限
                .issuedAt(now)
                .expiration(expiryDate)
                .signWith(SECRET_KEY)
                .compact();
    }

    /**
     * 解析並驗證 JWT Token，提取出 Claims (裡面的資料)
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(SECRET_KEY)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * 是否為登入用的 Access Token。
     * 其他用途的 token（例如 LINE 綁定 state）帶有 purpose claim，不可拿來當作登入憑證。
     */
    public boolean isAccessToken(Claims claims) {
        return claims.get(PURPOSE_CLAIM) == null;
    }

    // ─── LINE 帳號綁定的 OAuth state ───────────────────────────────────────

    /**
     * 產生 LINE 綁定流程的 state：簽章過、10 分鐘內有效、只能用於 LINE 綁定。
     * <p>
     * 取代原本直接把 memberId 放進 state 的做法，避免攻擊者竄改 state，
     * 把自己的 LINE 帳號綁到別人的會員帳號上（OAuth 帳號綁定攻擊 / CSRF）。
     */
    public String generateLineBindingState(Long memberId) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(PURPOSE_CLAIM, LINE_BINDING_PURPOSE)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + LINE_BINDING_STATE_EXPIRATION))
                .signWith(SECRET_KEY)
                .compact();
    }

    /**
     * 驗證 LINE 綁定 state 並取出 memberId。
     *
     * @throws io.jsonwebtoken.JwtException 簽章錯誤或已過期
     * @throws IllegalArgumentException     不是 LINE 綁定用途的 token
     */
    public Long parseLineBindingState(String state) {
        Claims claims = parseToken(state);
        if (!LINE_BINDING_PURPOSE.equals(claims.get(PURPOSE_CLAIM, String.class))) {
            throw new IllegalArgumentException("state 用途不符");
        }
        return Long.valueOf(claims.getSubject());
    }
}
