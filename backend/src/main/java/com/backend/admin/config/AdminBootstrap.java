package com.backend.admin.config;

import com.backend.admin.service.AdminAuthService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 后台初始化：默认管理员账号引导（仅 admin_user 集合为空时）。
 * 模拟配置种子见 SimulationConfigSeed（P3）。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AdminBootstrap {

    private final AdminAuthService authService;

    @Value("${admin.auth.default-username:}")
    private String defaultUsername;

    @Value("${admin.auth.default-password:}")
    private String defaultPassword;

    @PostConstruct
    public void init() {
        if (defaultUsername == null || defaultUsername.isBlank()
                || defaultPassword == null || defaultPassword.isBlank()) {
            log.info("AdminBootstrap: 未配置 admin.auth.default-username / default-password，跳过创建初始管理员");
            return;
        }
        if (defaultPassword.length() < 8) {
            log.warn("AdminBootstrap: 初始管理员密码短于 8 位，仅建议用于本地演示");
        }
        authService.createDefaultAccountIfAbsent(defaultUsername.trim(), defaultPassword);
    }
}
