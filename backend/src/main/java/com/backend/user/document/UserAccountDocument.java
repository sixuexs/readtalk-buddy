package com.backend.user.document;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * 用户账号（小程序端 / 浏览器用户端统一账号体系）。
 *
 * <p>与后台管理员 {@code admin_user} 完全隔离：不同集合、不同 token 密钥、不同拦截器。
 */
@Document("user_account")
@Data
@NoArgsConstructor
public class UserAccountDocument {

    /** 自增数字 ID（counters 序列生成），同时作为业务集合中的 userId。 */
    @Id
    private Long id;

    @Indexed(unique = true)
    private String username;

    /** BCrypt 哈希，不存明文。 */
    private String passwordHash;

    private String nickname;

    /** 头像（emoji 或 URL），可空。 */
    private String avatar;

    private boolean enabled = true;

    /** 每次登出/改密自增，旧 token 立即失效。 */
    private int tokenVersion;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastLoginAt;
}
