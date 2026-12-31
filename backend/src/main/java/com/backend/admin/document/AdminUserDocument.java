package com.backend.admin.document;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

/**
 * 后台管理员账号。role 预留 RBAC 扩展，本期恒为 "admin"。
 */
@Document("admin_user")
@Data
@NoArgsConstructor
public class AdminUserDocument {

    @Id
    private String id;

    @Indexed(unique = true)
    private String username;

    /** BCrypt 哈希 */
    private String passwordHash;

    private String role = "admin";

    /** 是否启用；停用后无法登录且已签发 token 立即失效。历史文档缺字段按启用处理。 */
    private boolean enabled = true;

    /** token 版本：登出 / 改密 / 停用 / 重置密码时自增，旧 token 全部失效。 */
    private int tokenVersion = 0;

    private LocalDateTime lastLoginAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
