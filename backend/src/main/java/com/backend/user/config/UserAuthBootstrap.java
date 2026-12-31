package com.backend.user.config;

import com.backend.document.ContactDocument;
import com.backend.document.ConversationDetailDocument;
import com.backend.document.ConversationDocument;
import com.backend.document.TrainingPlanDocument;
import com.backend.document.UserProfileDocument;
import com.backend.document.WeeklyReportDocument;
import com.backend.repository.UserProfileRepository;
import com.backend.user.UserContext;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import com.backend.user.service.UserIdGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户体系启动引导（幂等）：
 * <ol>
 *   <li>把历史单用户数据的空 userId 归属到演示用户 1（conversation / conversation_detail /
 *       contacts / user_profile / training_plans / weekly_reports）；</li>
 *   <li>账号集合为空且配置了 user.auth.default-username / default-password 时创建演示账号（ID=1，对应历史演示数据）；</li>
 *   <li>对齐自增 ID 序列，保证新注册用户 ID 不与已有账号冲突。</li>
 * </ol>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class UserAuthBootstrap implements ApplicationRunner {

    private static final long LEGACY_ASSIST_USER_ID = 1001L;

    private final UserAccountRepository userRepo;
    private final UserProfileRepository profileRepo;
    private final UserIdGenerator idGenerator;
    private final MongoTemplate mongoTemplate;

    @Value("${user.auth.default-username:}")
    private String defaultUsername;

    @Value("${user.auth.default-password:}")
    private String defaultPassword;

    @Override
    public void run(ApplicationArguments args) {
        try {
            backfillLegacyOwnership();
        } catch (Exception e) {
            // MongoDB 不可用时不阻断应用启动（与项目现有降级风格一致）
            log.warn("用户数据归属 backfill 失败（跳过）: {}", e.getMessage());
        }
        try {
            createDemoAccountIfAbsent();
            alignSequence();
        } catch (Exception e) {
            log.error("用户账号引导失败: {}", e.getMessage(), e);
        }
    }

    /** 历史单用户数据归属到演示用户 1。 */
    private void backfillLegacyOwnership() {
        List<Class<?>> collections = List.of(
                ContactDocument.class,
                ConversationDocument.class,
                ConversationDetailDocument.class,
                UserProfileDocument.class,
                TrainingPlanDocument.class,
                WeeklyReportDocument.class);
        for (Class<?> type : collections) {
            try {
                var res = mongoTemplate.updateMulti(
                        Query.query(Criteria.where("userId").is(null)),
                        Update.update("userId", UserContext.DEFAULT_USER_ID),
                        type);
                if (res.getModifiedCount() > 0) {
                    log.info("用户归属 backfill: {} 条 {} → userId=1", res.getModifiedCount(), type.getSimpleName());
                }
            } catch (Exception e) {
                log.warn("用户归属 backfill 失败（{}）: {}", type.getSimpleName(), e.getMessage());
            }
        }
        // 旧版沟通辅助使用 assist.default-user-id=1001，一并归到演示用户
        for (Class<?> type : List.of(ConversationDocument.class, ConversationDetailDocument.class)) {
            try {
                var res = mongoTemplate.updateMulti(
                        Query.query(Criteria.where("userId").is(LEGACY_ASSIST_USER_ID)),
                        Update.update("userId", UserContext.DEFAULT_USER_ID),
                        type);
                if (res.getModifiedCount() > 0) {
                    log.info("旧版沟通辅助数据归属修正: {} 条 {} → userId=1", res.getModifiedCount(), type.getSimpleName());
                }
            } catch (Exception e) {
                log.warn("旧版沟通辅助数据归属修正失败（{}）: {}", type.getSimpleName(), e.getMessage());
            }
        }
    }

    /** 用户集合为空且配置了初始账号时创建演示账号（ID=1），并保证演示用户有画像文档。 */
    private void createDemoAccountIfAbsent() {
        boolean configured = defaultUsername != null && !defaultUsername.isBlank()
                && defaultPassword != null && !defaultPassword.isBlank();
        if (userRepo.count() == 0) {
            if (!configured) {
                log.info("UserAuthBootstrap: 未配置 user.auth.default-username / default-password，跳过创建演示账号");
            } else {
                if (defaultPassword.length() < 8) {
                    log.warn("UserAuthBootstrap: 演示账号初始密码短于 8 位，仅建议用于本地演示");
                }
                createDemoAccount(defaultUsername.trim(), defaultPassword);
            }
        }
        ensureDemoProfile();
    }

    /** 创建演示账号（ID=1，绑定历史演示数据）。 */
    private void createDemoAccount(String username, String rawPassword) {
        UserAccountDocument demo = new UserAccountDocument();
        demo.setId(UserContext.DEFAULT_USER_ID);
        demo.setUsername(username);
        demo.setPasswordHash(new BCryptPasswordEncoder().encode(rawPassword));
        demo.setNickname("示例用户");
        demo.setEnabled(true);
        demo.setTokenVersion(0);
        LocalDateTime now = LocalDateTime.now();
        demo.setCreatedAt(now);
        demo.setUpdatedAt(now);
        userRepo.save(demo);
        log.warn("UserAuthBootstrap: 已创建演示账号 [{}]（使用配置的初始密码，仅供本地演示，请勿用于生产）", username);
    }

    /** 演示用户（ID=1）缺少画像文档时补一份默认名片，避免历史单用户数据无画像。 */
    private void ensureDemoProfile() {
        if (userRepo.existsById(UserContext.DEFAULT_USER_ID) && profileRepo.findByUserId(UserContext.DEFAULT_USER_ID).isEmpty()) {
            UserProfileDocument profile = new UserProfileDocument();
            profile.setId("default");
            profile.setUserId(UserContext.DEFAULT_USER_ID);
            profile.setDisplayName("示例用户");
            profile.setLastUpdated(LocalDateTime.now());
            profileRepo.save(profile);
        }
    }

    private void alignSequence() {
        long maxId = userRepo.findAll().stream()
                .map(UserAccountDocument::getId)
                .filter(java.util.Objects::nonNull)
                .mapToLong(Long::longValue)
                .max()
                .orElse(0L);
        idGenerator.ensureAtLeast(Math.max(maxId, 0L));
    }
}
