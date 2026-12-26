package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// GET /api/simulation/sessions 返回的单条会话摘要（前端 SessionSummary）
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SessionSummaryDto {

    private String sessionId;

    private String theme;

    private String personality;

    // 未评分返回 null，前端会显示 --
    private Integer score;

    private int messageCount;

    // 毫秒时间戳
    private Long lastActivity;

    private Long createdAt;

    private Long scoredAt;

    private String focusSubSkill;
}
