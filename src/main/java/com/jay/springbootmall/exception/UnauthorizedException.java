package com.jay.springbootmall.exception;

/**
 * 身分驗證失敗（例如登入帳密錯誤、內部 API 金鑰不正確），對應 HTTP 401。
 * 與「已登入但權限不足」的 403 區分。
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
