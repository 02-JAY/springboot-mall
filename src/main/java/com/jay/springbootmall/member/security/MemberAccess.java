package com.jay.springbootmall.member.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 會員資源的存取判斷，供 {@code @PreAuthorize("@memberAccess.isSelfOrAdmin(#id)")} 使用。
 * <p>
 * 防止越權存取（IDOR）：網址上的會員 ID 必須等於 JWT 內的 memberId，管理員例外。
 * memberId 由 JwtAuthenticationFilter 放在 {@link Authentication#getDetails()}。
 */
@Component("memberAccess")
public class MemberAccess {

    private static final String ROLE_ADMIN = "ROLE_ADMIN";

    public boolean isSelfOrAdmin(Long memberId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || memberId == null) {
            return false;
        }
        if (isAdmin(auth)) {
            return true;
        }
        return memberId.equals(currentMemberId(auth));
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(authority -> ROLE_ADMIN.equals(authority.getAuthority()));
    }

    private static Long currentMemberId(Authentication auth) {
        Object details = auth.getDetails();
        if (details instanceof Number number) {
            return number.longValue();
        }
        return null;
    }
}
