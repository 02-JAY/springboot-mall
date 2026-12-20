package com.jay.springbootmall.member.controller;

import com.jay.springbootmall.member.dto.LoginRequest;
import com.jay.springbootmall.member.dto.MemberResponse;
import com.jay.springbootmall.member.dto.RegisterRequest;
import com.jay.springbootmall.member.dto.UpdatePasswordRequest;
import com.jay.springbootmall.member.model.Member;
import com.jay.springbootmall.member.model.Role;
import com.jay.springbootmall.member.service.MemberService;
import com.jay.springbootmall.util.JwtUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Tag(name = "會員前台 API", description = "提供一般使用者註冊、個人資料管理、安全設定等功能")
@RestController
@RequestMapping("/api/v1/members") // 統一 v1 版本管理
public class MemberClientController {

    private final MemberService memberService;
    private final JwtUtils jwtUtils;

    // 遵循現代化建構子注入，不使用 @Autowired 變數注入
    public MemberClientController(MemberService memberService, JwtUtils jwtUtils) {
        this.memberService = memberService;
        this.jwtUtils = jwtUtils;
    }

    @Operation(summary = "會員註冊", description = "提供新使用者透過 Email 進行商城帳號註冊。註冊成功後預設為啟用狀態，且尚未綁定 LINE ID。")
    @PostMapping("/register")
    public ResponseEntity<MemberResponse> register(@Valid @RequestBody RegisterRequest request) {
        MemberResponse response = memberService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @Operation(summary = "取得個人資料詳情", description = "查詢會員帳號資訊、狀態與角色。只能查詢自己的資料，管理員可查詢任何會員。")
    @PreAuthorize("@memberAccess.isSelfOrAdmin(#id)")
    @GetMapping("/{id}")
    public ResponseEntity<MemberResponse> getMemberProfile(@PathVariable Long id) {
        MemberResponse response = memberService.getMemberById(id);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    @Operation(summary = "修改會員密碼", description = "密碼以 JSON body 傳送。會先透過 BCrypt 驗證舊密碼，通過後才寫入新密碼雜湊。只能修改自己的密碼。")
    @PreAuthorize("@memberAccess.isSelfOrAdmin(#id)")
    @PutMapping("/{id}/password")
    public ResponseEntity<Void> updatePassword(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePasswordRequest request) {
        memberService.updatePassword(id, request.getOldPassword(), request.getNewPassword());
        return ResponseEntity.status(HttpStatus.OK).build();
    }

    @Operation(summary = "會員登入", description = "使用者輸入 Email 與密碼進行驗證。驗證成功後回傳 JWT；帳號或密碼錯誤回傳 401。")
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@Valid @RequestBody LoginRequest request) {

        // 1. 呼叫 Service 進行密碼驗證，並取得登入成功的 Member Entity
        Member member = memberService.login(request);

        // 2. 動態將該會員擁有的 Roles 轉為 String Set (例如：["ROLE_MEMBER", "ROLE_ADMIN"])
        Set<String> roles = member.getRoles().stream()
                .map(Role::getRoleName)
                .collect(Collectors.toSet());

        // 3. 帶入該會員的「真實 ID」與「Email」產生 Token
        String jwtToken = jwtUtils.generateToken(member.getId(), member.getEmail(), roles);

        // 4. 回傳 token 與真實的 memberId 給前端
        Map<String, Object> response = new HashMap<>();
        response.put("token", jwtToken);
        response.put("memberId", member.getId());

        return ResponseEntity.ok(response);
    }

    @Operation(summary = "取得 LINE 綁定授權網址",
            description = "LINE 帳號綁定第 1 步：回傳 LINE 授權網址，前端將使用者導向該網址。網址中的 state 由後端簽發，10 分鐘內有效。只能為自己的帳號發起綁定。")
    @PreAuthorize("@memberAccess.isSelfOrAdmin(#id)")
    @GetMapping("/{id}/line-binding/authorize-url")
    public ResponseEntity<Map<String, String>> getLineBindingAuthorizeUrl(@PathVariable Long id) {
        String authorizeUrl = memberService.createLineBindingAuthorizeUrl(id);
        return ResponseEntity.ok(Map.of("authorizeUrl", authorizeUrl));
    }

    @Operation(summary = "LINE OAuth 回傳進入點 (Callback)",
            description = "LINE 帳號綁定第 2 步：LINE 授權後會把瀏覽器導回此網址（不帶 JWT，因此為公開 API）。後端驗證 state 的簽章與期限後，才向 LINE 換取 User ID 並完成綁定。")
    @GetMapping("/callback") // 必須是 GET，且路徑與 LINE 後台設定完全一致
    public ResponseEntity<MemberResponse> lineCallback(
            @RequestParam String code,
            @RequestParam String state) {
        MemberResponse response = memberService.completeLineBinding(code, state);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "透過 LINE ID 查詢會員資料（內部 API）",
            description = "提供內部 LINE Bot 根據 LINE User ID 查詢是否為已綁定會員。需在 Header 帶入 X-Internal-Api-Key，不使用會員 JWT。")
    @GetMapping("/by-line-id")
    public ResponseEntity<MemberResponse> getMemberByLineUserId(@RequestParam String lineUserId) {
        MemberResponse response = memberService.getMemberByLineUserId(lineUserId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
