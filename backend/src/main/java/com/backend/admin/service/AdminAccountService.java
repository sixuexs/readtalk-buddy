package com.backend.admin.service;

import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.model.AdminAccountRow;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.repository.AdminUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 管理员账号管理（列表 / 新增 / 启用停用 / 重置密码）。
 *
 * <p>安全约束：
 * <ul>
 *   <li>停用 / 重置密码会自增 tokenVersion，使目标管理员已签发 token 立即失效；</li>
 *   <li>不能停用当前登录账号；至少保留一个启用的管理员；</li>
 *   <li>重置本人密码一律拒绝（请走右上角「修改密码」，校验旧密码）；</li>
 *   <li>所有写操作写审计（admin_create / admin_enable / admin_disable / admin_password_reset）。</li>
 * </ul>
 * 单角色模型（role 恒为 "admin"），不返回密码哈希与 tokenVersion。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminAccountService {

    static final String TARGET_TYPE = "admin_user";
    static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,32}$");
    static final int MIN_PASSWORD_LEN = 8;
    static final int MAX_PASSWORD_LEN = 64;

    private final AdminUserRepository adminRepo;
    private final AdminAuditService audit;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** 全部管理员（按创建时间升序）。 */
    public List<AdminAccountRow> list(String operator) {
        return nullSafe(adminRepo.findAll()).stream()
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparing(AdminUserDocument::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AdminUserDocument::getUsername, Comparator.nullsLast(String::compareTo)))
                .map(u -> toRow(u, operator))
                .toList();
    }

    /** 新增管理员（默认启用、角色 admin、tokenVersion=0）。 */
    public AdminAccountRow create(String operator, String rawUsername, String rawPassword, String ip) {
        String username = rawUsername == null ? "" : rawUsername.trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new AdminApiException(400, "用户名需为 3~32 位字母、数字或下划线");
        }
        validatePassword(rawPassword);
        if (adminRepo.findByUsername(username).isPresent()) {
            throw new AdminApiException(409, "用户名已存在");
        }
        AdminUserDocument user = new AdminUserDocument();
        user.setUsername(username);
        user.setPasswordHash(encoder.encode(rawPassword));
        user.setRole("admin");
        user.setEnabled(true);
        user.setTokenVersion(0);
        LocalDateTime now = LocalDateTime.now();
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        try {
            adminRepo.save(user);
        } catch (DuplicateKeyException e) {
            throw new AdminApiException(409, "用户名已存在");
        }
        audit.record(operator, "admin_create", TARGET_TYPE, username, null, ip);
        log.info("后台新增管理员: {} by {}", username, operator);
        return toRow(user, operator);
    }

    /** 启用 / 停用管理员；停用自增 tokenVersion 立即吊销已签发 token。 */
    public AdminAccountRow setEnabled(String operator, String id, boolean enabled, String ip) {
        AdminUserDocument target = require(id);
        if (target.isEnabled() == enabled) {
            return toRow(target, operator);
        }
        if (!enabled) {
            if (Objects.equals(target.getUsername(), operator)) {
                throw new AdminApiException(400, "不能停用当前登录账号");
            }
            if (countEnabled() <= 1) {
                throw new AdminApiException(400, "至少保留一个启用的管理员");
            }
        }
        target.setEnabled(enabled);
        if (!enabled) {
            target.setTokenVersion(target.getTokenVersion() + 1);
        }
        target.setUpdatedAt(LocalDateTime.now());
        adminRepo.save(target);
        audit.record(operator, enabled ? "admin_enable" : "admin_disable",
                TARGET_TYPE, target.getUsername(), "enabled=" + enabled, ip);
        log.info("后台{}管理员: {} by {}", enabled ? "启用" : "停用", target.getUsername(), operator);
        return toRow(target, operator);
    }

    /** 重置其他管理员密码：更新哈希并自增 tokenVersion，旧密码与旧 token 立即失效。 */
    public void resetPassword(String operator, String id, String newPassword, String ip) {
        AdminUserDocument target = require(id);
        if (Objects.equals(target.getUsername(), operator)) {
            throw new AdminApiException(400, "修改本人密码请使用右上角「修改密码」");
        }
        validatePassword(newPassword);
        target.setPasswordHash(encoder.encode(newPassword));
        target.setTokenVersion(target.getTokenVersion() + 1);
        target.setUpdatedAt(LocalDateTime.now());
        adminRepo.save(target);
        audit.record(operator, "admin_password_reset", TARGET_TYPE, target.getUsername(), null, ip);
        log.info("后台重置管理员密码: {} by {}", target.getUsername(), operator);
    }

    // ──── 内部工具 ────

    private AdminUserDocument require(String id) {
        if (id == null || id.isBlank()) {
            throw new AdminApiException(404, "管理员不存在");
        }
        return adminRepo.findById(id).orElseThrow(() -> new AdminApiException(404, "管理员不存在"));
    }

    private long countEnabled() {
        return nullSafe(adminRepo.findAll()).stream()
                .filter(u -> u != null && u.isEnabled())
                .count();
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LEN) {
            throw new AdminApiException(400, "密码至少 8 位");
        }
        if (password.length() > MAX_PASSWORD_LEN) {
            throw new AdminApiException(400, "密码最多 " + MAX_PASSWORD_LEN + " 位");
        }
    }

    private static AdminAccountRow toRow(AdminUserDocument u, String operator) {
        return new AdminAccountRow(
                u.getId(),
                u.getUsername(),
                u.getRole() == null || u.getRole().isBlank() ? "admin" : u.getRole(),
                u.isEnabled(),
                Objects.equals(u.getUsername(), operator),
                u.getLastLoginAt(),
                u.getCreatedAt(),
                u.getUpdatedAt());
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}
