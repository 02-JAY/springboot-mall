package com.jay.springbootmall.member.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密碼請求。密碼放在 JSON body 傳遞，避免出現在網址（伺服器 log、瀏覽器歷史、proxy 紀錄）。
 */
@Schema(description = "修改密碼請求參數")
public class UpdatePasswordRequest {

    @Schema(description = "目前的密碼", example = "password123")
    @NotBlank(message = "舊密碼不能為空")
    private String oldPassword;

    @Schema(description = "新密碼（8～64 個字元）", example = "newPassword456")
    @NotBlank(message = "新密碼不能為空")
    @Size(min = 8, max = 64, message = "新密碼長度需為 8～64 個字元")
    private String newPassword;

    public String getOldPassword() {
        return oldPassword;
    }

    public void setOldPassword(String oldPassword) {
        this.oldPassword = oldPassword;
    }

    public String getNewPassword() {
        return newPassword;
    }

    public void setNewPassword(String newPassword) {
        this.newPassword = newPassword;
    }
}
