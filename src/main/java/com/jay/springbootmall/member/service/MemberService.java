package com.jay.springbootmall.member.service;

import com.jay.springbootmall.member.dto.LoginRequest;
import com.jay.springbootmall.member.dto.MemberResponse;
import com.jay.springbootmall.member.dto.RegisterRequest;
import com.jay.springbootmall.member.model.Member;

public interface MemberService {
    // 【Create】註冊新會員
    MemberResponse register(RegisterRequest request);

    // 【Read】透過 ID 查詢會員
    MemberResponse getMemberById(Long id);

    // 【LINE 綁定 1/2】產生 LINE 授權網址（state 為簽章過、10 分鐘有效的 token）
    String createLineBindingAuthorizeUrl(Long memberId);

    // 【LINE 綁定 2/2】LINE 導回後：驗證 state、向 LINE 換取 lineUserId 並寫入會員
    MemberResponse completeLineBinding(String code, String state);

    // 【Update】修改密碼
    void updatePassword(Long id, String oldPassword, String newPassword);

    // 【Delete】停用會員帳號（軟刪除）
    void disableMember(Long id);

    // 登入驗證方法，成功則回傳會員資料；帳密錯誤拋出 UnauthorizedException（401）
    Member login(LoginRequest request);

    // 透過 LINE User ID 查詢會員（供內部 LINE Bot 使用）
    MemberResponse getMemberByLineUserId(String lineUserId);
}
