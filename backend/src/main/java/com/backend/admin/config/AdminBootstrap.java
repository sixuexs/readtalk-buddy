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

    @Value("${admin.auth.default-username:admin}")
    private String defaultUsername;

    @Value("${admin.auth.default-password:admin123}")
    private String defaultPassword;

    @PostConstruct
    public void init() {
        authService.createDefaultAccountIfAbsent(defaultUsername, defaultPassword);
    }
}
