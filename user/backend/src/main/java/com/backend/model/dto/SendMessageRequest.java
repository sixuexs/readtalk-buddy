package com.backend.model.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

// POST /api/simulation/send 请求体
// 前端字段名是 scenarioId（实际传的是 sessionId），同时兼容 sessionId
@Data
@NoArgsConstructor
public class SendMessageRequest {

    private String scenarioId;

    private String sessionId;

    private String message;

    public String resolveSessionId() {
        if (sessionId != null && !sessionId.isBlank()) {
            return sessionId.trim();
        }
        return scenarioId == null ? null : scenarioId.trim();
    }
}
