package com.backend.admin.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 管理员账号列表行（不返回密码哈希 / tokenVersion）。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminAccountRow {

    private String id;
    private String username;
    private String role;
    private boolean enabled;
    /** 是否为当前登录管理员本人（前端据此禁用「停用」「重置密码」） */
    private boolean self;
    private LocalDateTime lastLoginAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
