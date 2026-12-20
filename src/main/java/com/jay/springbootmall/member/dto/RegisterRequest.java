package com.jay.springbootmall.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "會員註冊請求參數")
public class RegisterRequest {

    @Schema(description = "電子信箱（登入帳號）", example = "newuser@example.com")
    @NotBlank(message = "Email 不能為空")
    @Email(message = "Email 格式不正確")
    private String email;

    @Schema(description = "密碼（8～64 個字元）", example = "password123")
    @NotBlank(message = "密碼不能為空")
    @Size(min = 8, max = 64, message = "密碼長度需為 8～64 個字元")
    private String password;

    // 註冊時不接受前端指定 LINE ID（只能透過 LINE OAuth 綁定），Service 也會忽略此欄位
    @Schema(hidden = true)
    private String lineUserId;

    // Getters and Setters
    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getLineUserId() {
        return lineUserId;
    }

    public void setLineUserId(String lineUserId) {
        this.lineUserId = lineUserId;
    }
}
