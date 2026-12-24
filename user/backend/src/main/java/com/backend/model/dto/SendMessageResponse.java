package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

// POST /api/simulation/send 响应体
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageResponse {

    private String sessionId;

    private ChatMessageDto reply;

    // 本次发送后是否触发了自动评分
    private boolean scored;

    // 评分结果（未评分时为 null）：score / dimensions / summary / evidence 等
    private Map<String, Object> scoreResult;

    // 用户消息条数（便于前端提示“再聊 N 轮就能评分”）
    private int userMessageCount;

    // 自动评分阈值
    private int scoreAfter;
}
