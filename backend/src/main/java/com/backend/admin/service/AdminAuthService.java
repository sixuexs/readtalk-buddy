package com.backend.admin.service;

import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.LoginResult;
import com.backend.admin.repository.AdminUserRepository;
import com.backend.admin.security.AdminTokenService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理员认证：登录（BCrypt 校验 + HMAC token + 失败锁定）、改密、默认账号引导。
 *
 * <p>锁定策略（内存态，演示级）：同用户名连续失败 5 次锁 10 分钟。
 */
@Service
@Slf4j
public class AdminAuthService {

    static final int MAX_FAILS = 5;
    static final long LOCK_MILLIS = 10 * 60 * 1000L;

    private final AdminUserRepository userRepo;
    private final AdminAuditService audit;
    private final AdminTokenService tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public AdminAuthService(AdminUserRepository userRepo, AdminAuditService audit, AdminTokenService tokens) {
        this.userRepo = userRepo;
        this.audit = audit;
        this.tokens = tokens;
    }

    public LoginResult login(String username, String password, String ip) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new AdminApiException(400, "用户名与密码不能为空");
        }
        Attempt att = attempts.get(username);
        if (att != null && att.lockUntil > System.currentTimeMillis()) {
            throw new AdminApiException(429, "失败次数过多，请 10 分钟后再试");
        }
        AdminUserDocument user = userRepo.findByUsername(username).orElse(null);
        if (user == null || !encoder.matches(password, user.getPasswordHash())) {
            recordFail(username);
            audit.record(username, "login_failed", "admin_user", username, null, ip);
            throw new AdminApiException(401, "用户名或密码错误");
        }
        if (!user.isEnabled()) {
            audit.record(username, "login_failed", "admin_user", username, "disabled", ip);
            throw new AdminApiException(403, "账号已停用，请联系其他管理员启用");
        }
        attempts.remove(username);
        user.setLastLoginAt(LocalDateTime.now());
        userRepo.save(user);
        AdminTokenService.IssuedToken issued = tokens.issueWithVersion(username, user.getTokenVersion());
        audit.record(username, "login", "admin_user", username, null, ip);
        return new LoginResult(issued.token(), username, issued.expiresAtMillis());
    }

    /** 登出：自增 tokenVersion，使该管理员所有已签发 token 立即失效。 */
    public void logout(String username, String ip) {
        if (username == null || username.isBlank()) {
            return;
        }
        AdminUserDocument user = userRepo.findByUsername(username).orElse(null);
        if (user == null) {
            return;
        }
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setUpdatedAt(LocalDateTime.now());
        userRepo.save(user);
        audit.record(username, "logout", "admin_user", username, null, ip);
    }

    public void changePassword(String username, String oldPassword, String newPassword, String ip) {
        AdminUserDocument user = userRepo.findByUsername(username)
                .orElseThrow(() -> new AdminApiException(404, "账号不存在"));
        if (oldPassword == null || !encoder.matches(oldPassword, user.getPasswordHash())) {
            throw new AdminApiException(400, "旧密码不正确");
        }
        if (newPassword == null || newPassword.length() < 8) {
            throw new AdminApiException(400, "新密码至少 8 位");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        // 改密后旧 token 全部失效（含当前 token），需用新密码重新登录
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setUpdatedAt(LocalDateTime.now());
        userRepo.save(user);
        audit.record(username, "password_change", "admin_user", username, null, ip);
    }

    /** 首启引导：admin_user 集合为空时创建默认账号（AdminBootstrap 调用）。 */
    public void createDefaultAccountIfAbsent(String username, String rawPassword) {
        if (userRepo.count() > 0) {
            return;
        }
        AdminUserDocument user = new AdminUserDocument();
        user.setUsername(username);
        user.setPasswordHash(encoder.encode(rawPassword));
        user.setRole("admin");
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userRepo.save(user);
        log.warn("AdminBootstrap: 已创建默认管理员账号 [{}]（演示默认密码，请登录后立即修改）", username);
    }

    private void recordFail(String username) {
        long now = System.currentTimeMillis();
        attempts.compute(username, (k, old) -> {
            boolean reset = old == null || (old.lockUntil > 0 && old.lockUntil <= now);
            int fails = reset ? 1 : old.fails + 1;
            long lockUntil = fails >= MAX_FAILS ? now + LOCK_MILLIS : 0;
            return new Attempt(fails, lockUntil);
        });
    }

    private record Attempt(int fails, long lockUntil) {}
}
