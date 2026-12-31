package com.backend.user.service;

import com.backend.analytics.UserEventTypes;
import com.backend.analytics.service.UserEventService;
import com.backend.document.UserProfileDocument;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.model.UserAuthException;
import com.backend.user.repository.UserAccountRepository;
import com.backend.user.security.UserTokenService;
import com.backend.repository.UserProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 用户账号认证：注册、登录（BCrypt + HMAC token + 失败锁定）、查询、登出、改密。
 *
 * <p>锁定策略（内存态，演示级）：同用户名连续失败 5 次锁 10 分钟。
 */
@Service
@Slf4j
public class UserAuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{3,20}$");
    private static final int MIN_PASSWORD = 6;
    private static final int MAX_PASSWORD = 64;
    private static final int MAX_FAILS = 5;
    private static final long LOCK_MILLIS = 10 * 60 * 1000L;

    private final UserAccountRepository userRepo;
    private final UserProfileRepository profileRepo;
    private final UserIdGenerator idGenerator;
    private final UserTokenService tokens;
    private final UserEventService eventService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public UserAuthService(UserAccountRepository userRepo,
                           UserProfileRepository profileRepo,
                           UserIdGenerator idGenerator,
                           UserTokenService tokens,
                           UserEventService eventService) {
        this.userRepo = userRepo;
        this.profileRepo = profileRepo;
        this.idGenerator = idGenerator;
        this.tokens = tokens;
        this.eventService = eventService;
    }

    // ────────────────────────── 注册 / 登录 ──────────────────────────

    public Map<String, Object> register(String rawUsername, String password, String rawNickname) {
        String username = normalizeUsername(rawUsername);
        validatePassword(password);
        if (userRepo.existsByUsername(username)) {
            throw new UserAuthException(409, "用户名已被占用");
        }
        String nickname = normalizeNickname(rawNickname, username);
        LocalDateTime now = LocalDateTime.now();

        UserAccountDocument account = new UserAccountDocument();
        account.setId(idGenerator.nextId());
        account.setUsername(username);
        account.setPasswordHash(encoder.encode(password));
        account.setNickname(nickname);
        account.setEnabled(true);
        account.setTokenVersion(0);
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        try {
            userRepo.save(account);
        } catch (DuplicateKeyException e) {
            throw new UserAuthException(409, "用户名已被占用");
        }

        // 新用户初始化空画像（名片默认显示昵称），与演示用户 id="default" 区分
        UserProfileDocument profile = new UserProfileDocument();
        profile.setId("profile-" + account.getId());
        profile.setUserId(account.getId());
        profile.setDisplayName(nickname);
        profile.setLastUpdated(now);
        profileRepo.save(profile);

        log.info("新用户注册: id={}, username={}", account.getId(), username);
        return buildAuthResult(account);
    }

    public Map<String, Object> login(String rawUsername, String password) {
        String username = rawUsername == null ? "" : rawUsername.trim();
        if (username.isEmpty() || password == null || password.isEmpty()) {
            throw new UserAuthException(400, "用户名与密码不能为空");
        }
        Attempt att = attempts.get(username);
        if (att != null && att.lockUntil > System.currentTimeMillis()) {
            throw new UserAuthException(429, "失败次数过多，请 10 分钟后再试");
        }
        UserAccountDocument account = userRepo.findByUsername(username).orElse(null);
        if (account == null || !encoder.matches(password, account.getPasswordHash())) {
            recordFail(username);
            throw new UserAuthException(401, "用户名或密码错误");
        }
        if (!account.isEnabled()) {
            throw new UserAuthException(403, "账号已停用");
        }
        attempts.remove(username);
        account.setLastLoginAt(LocalDateTime.now());
        userRepo.save(account);
        eventService.record(account.getId(), UserEventTypes.LOGIN, null);
        return buildAuthResult(account);
    }

    // ────────────────────────── 查询 / 登出 / 改密 ──────────────────────────

    public Map<String, Object> me(long userId) {
        UserAccountDocument account = requireAccount(userId);
        return toView(account);
    }

    /** 登出：tokenVersion 自增，使该用户已签发的 token 全部失效。 */
    public void logout(long userId) {
        UserAccountDocument account = requireAccount(userId);
        account.setTokenVersion(account.getTokenVersion() + 1);
        account.setUpdatedAt(LocalDateTime.now());
        userRepo.save(account);
    }

    /** 修改密码：校验旧密码 → 更新哈希 → tokenVersion 自增并签发新 token（旧 token 失效）。 */
    public Map<String, Object> changePassword(long userId, String oldPassword, String newPassword) {
        UserAccountDocument account = requireAccount(userId);
        if (oldPassword == null || !encoder.matches(oldPassword, account.getPasswordHash())) {
            throw new UserAuthException(400, "旧密码不正确");
        }
        validatePassword(newPassword);
        account.setPasswordHash(encoder.encode(newPassword));
        account.setTokenVersion(account.getTokenVersion() + 1);
        account.setUpdatedAt(LocalDateTime.now());
        userRepo.save(account);
        UserTokenService.IssuedToken issued = tokens.issue(account.getId(), account.getTokenVersion());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", issued.token());
        data.put("expiresAt", issued.expiresAtMillis());
        return data;
    }

    // ────────────────────────── 内部工具 ──────────────────────────

    private UserAccountDocument requireAccount(long userId) {
        return userRepo.findById(userId)
                .orElseThrow(() -> new UserAuthException(404, "用户不存在"));
    }

    private Map<String, Object> buildAuthResult(UserAccountDocument account) {
        UserTokenService.IssuedToken issued = tokens.issue(account.getId(), account.getTokenVersion());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", issued.token());
        data.put("expiresAt", issued.expiresAtMillis());
        data.put("user", toView(account));
        return data;
    }

    private Map<String, Object> toView(UserAccountDocument account) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", account.getId());
        view.put("username", account.getUsername());
        view.put("nickname", account.getNickname());
        view.put("avatar", account.getAvatar() == null ? "" : account.getAvatar());
        view.put("createdAt", account.getCreatedAt());
        return view;
    }

    private String normalizeUsername(String raw) {
        String username = raw == null ? "" : raw.trim();
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new UserAuthException(400, "用户名需为 3-20 位字母、数字或下划线");
        }
        return username;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new UserAuthException(400, "密码至少 " + MIN_PASSWORD + " 位");
        }
        if (password.length() > MAX_PASSWORD) {
            throw new UserAuthException(400, "密码过长（最多 " + MAX_PASSWORD + " 位）");
        }
    }

    private String normalizeNickname(String rawNickname, String username) {
        String nickname = rawNickname == null ? "" : rawNickname.trim();
        if (nickname.isEmpty()) {
            return username;
        }
        return nickname.length() > 20 ? nickname.substring(0, 20) : nickname;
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

    private record Attempt(int fails, long lockUntil) {
    }
}
