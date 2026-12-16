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

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
