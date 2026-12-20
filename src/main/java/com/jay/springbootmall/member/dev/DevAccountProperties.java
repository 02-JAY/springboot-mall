package com.jay.springbootmall.member.dev;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 開發環境測試帳號設定（dev.accounts.*）。
 * <p>
 * Email 有預設值；密碼沒有預設值，需在本機 config/application.properties 設定，避免密碼進入版控：
 * <pre>
 * dev.accounts.admin.password=...
 * dev.accounts.member.password=...
 * </pre>
 */
@Component
@Profile("dev")
@ConfigurationProperties(prefix = "dev.accounts")
public class DevAccountProperties {

    private Account admin = new Account("admin@mall.local");
    private Account member = new Account("member@mall.local");

    public Account getAdmin() {
        return admin;
    }

    public void setAdmin(Account admin) {
        this.admin = admin;
    }

    public Account getMember() {
        return member;
    }

    public void setMember(Account member) {
        this.member = member;
    }

    public static class Account {
        private String email;
        private String password;

        public Account() {
        }

        public Account(String email) {
            this.email = email;
        }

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
    }
}
