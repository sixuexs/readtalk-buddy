package com.backend.admin.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 后台用户管理列表行（GET /api/admin/users）。
 *
 * <p>账号来自 {@code user_account}，会话/画像统计按其 userId 汇总（不含对话内容与社交关系）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserRow {

    private Long id;
    private String username;
    private String nickname;
    private String avatar;
    private boolean enabled;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime lastLoginAt;

    /** 会话总数 / 已评分会话数 / 画像综合分（无画像为 null）。 */
    private long conversationsTotal;
    private long conversationsScored;
    private Integer overallScore;
}
