package com.jay.springbootmall.member.init;

import com.jay.springbootmall.member.model.Role;
import com.jay.springbootmall.member.repository.RoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/**
 * 啟動時確保系統必要的角色存在（所有環境都會執行）。
 * <p>
 * 註冊流程會指派 ROLE_MEMBER，若資料庫缺少此角色，註冊會直接失敗；
 * 因此在啟動時補齊缺少的角色。已存在的角色不會被修改。
 */
@Component
@Order(0) // 需早於 dev 測試帳號初始化
public class RoleInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RoleInitializer.class);

    /** 系統必要角色：角色名稱 → 說明 */
    private static final Map<String, String> REQUIRED_ROLES = Map.of(
            "ROLE_MEMBER", "一般會員",
            "ROLE_ADMIN", "後台管理員"
    );

    private final RoleRepository roleRepository;

    public RoleInitializer(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        REQUIRED_ROLES.forEach((roleName, description) -> {
            if (roleRepository.findByRoleName(roleName).isEmpty()) {
                Role role = new Role();
                role.setRoleName(roleName);
                role.setDescription(description);
                roleRepository.save(role);
                log.info("已建立系統角色 {}", roleName);
            }
        });
    }
}
