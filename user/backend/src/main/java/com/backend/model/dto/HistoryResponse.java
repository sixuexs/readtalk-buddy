package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

// GET /api/simulation/history 响应体
@Data
@NoArgsConstructor
@AllArgsConstructor
public class HistoryResponse {

    private String sessionId;

    private List<ChatMessageDto> messages;

    private String theme;

    private String personality;

    // 未评分返回 null
    private Integer score;

    private boolean scored;
}
