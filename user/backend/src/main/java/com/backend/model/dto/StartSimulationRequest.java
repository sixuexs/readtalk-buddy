package com.backend.model.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

// POST /api/simulation/start 请求体
// 必需：theme + personality；其余为提升计划联动用的可选字段
@Data
@NoArgsConstructor
public class StartSimulationRequest {

    private String theme;

    private String personality;

    // 从关系图谱/联系人档案发起时带上
    private String relatedContactId;

    // 专项练习焦点子技能（16 个 key 之一），自由训练不传
    private String focusSubSkill;

    // 提升计划处方任务 id，评分后自动回销
    private String prescriptionTaskId;

    // 用户自评的初始状态（可空）
    private String selfState;
}
