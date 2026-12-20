package com.jay.springbootmall.member.dev;

import com.jay.springbootmall.member.dto.RegisterRequest;
import com.jay.springbootmall.member.model.Member;
import com.jay.springbootmall.member.model.Role;
import com.jay.springbootmall.member.repository.MemberRepository;
import com.jay.springbootmall.member.repository.RoleRepository;
import com.jay.springbootmall.member.service.MemberService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 開發環境專用：建立 Swagger 測試用的管理員與一般會員帳號。
 * <p>
 * - 只在 {@code dev} profile 啟用，正式環境不會載入。
 * - 帳號與密碼來自 {@link DevAccountProperties}（本機 config/application.properties），不寫在程式碼中；
 *   未設定密碼的帳號會略過不建立。
 * - 帳號已存在時不做任何修改（不會重設密碼）。
 * - 透過 MemberService.register 建立，與正式註冊流程一致（密碼 BCrypt 雜湊、預設 ROLE_MEMBER）。
 */
@Component
@Profile("dev")
@Order(10) // 需晚於 RoleInitializer
public class MemberDevDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MemberDevDataInitializer.class);

    private final DevAccountProperties devAccounts;
    private final MemberService memberService;
    private final MemberRepository memberRepository;
    private final RoleRepository roleRepository;

    public MemberDevDataInitializer(DevAccountProperties devAccounts,
                                    MemberService memberService,
                                    MemberRepository memberRepository,
                                    RoleRepository roleRepository) {
        this.devAccounts = devAccounts;
        this.memberService = memberService;
        this.memberRepository = memberRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        createIfAbsent(devAccounts.getAdmin(), true);
        createIfAbsent(devAccounts.getMember(), false);
    }

    private void createIfAbsent(DevAccountProperties.Account account, boolean grantAdmin) {
        if (account.getPassword() == null || account.getPassword().isBlank()) {
            log.info("[dev] 未設定 {} 的密碼，略過建立測試帳號", account.getEmail());
            return;
        }
        if (memberRepository.findByEmail(account.getEmail()).isPresent()) {
            log.info("[dev] 測試帳號 {} 已存在，略過", account.getEmail());
            return;
        }

        RegisterRequest request = new RegisterRequest();
        request.setEmail(account.getEmail());
        request.setPassword(account.getPassword());
        memberService.register(request);

        if (grantAdmin) {
            Member member = memberRepository.findByEmail(account.getEmail()).orElseThrow();
            Role adminRole = roleRepository.findByRoleName("ROLE_ADMIN").orElseThrow();
            member.getRoles().add(adminRole);
            memberRepository.save(member);
        }
        log.info("[dev] 已建立測試帳號 {}{}", account.getEmail(), grantAdmin ? "（管理員）" : "");
    }
}
