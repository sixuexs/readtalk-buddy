package com.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

// POST /api/simulation/start 响应体
@Data
@NoArgsConstructor
@AllArgsConstructor
public class StartSimulationResponse {

    private String sessionId;

    private ChatMessageDto greeting;

    // 本次会话实际使用的回复模式：siliconflow / modelscope / local
    private String mode;

    private String model;

    // 为空表示自由训练
    private String focusSubSkill;

    private Double focusBaseline;

    // 额外元信息（如大模型调用是否降级）
    private Map<String, Object> meta;
}
