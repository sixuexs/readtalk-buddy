package com.backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 情景模拟会话（一次训练）
@Entity
@Table(name = "simulation_session")
@Getter
@Setter
@NoArgsConstructor
public class SimulationSessionEntity {

    @Id
    private String sessionId;

    private String theme;

    private String personality;

    private String relatedContactId;

    // 专项练习焦点子技能（白名单短名），自由训练为 null
    private String focusSubSkill;

    // 练习开始时的子技能基线（均分）
    private Double focusBaseline;

    // 关联的处方任务 id（评分后自动回销）
    private String prescriptionTaskId;

    // 评分（null 表示未评分）
    private Integer score;

    @Lob
    private String evaluationJson;

    @Lob
    private String subScoresJson;

    private String selfState;

    @Lob
    private String selfComment;

    private Long createdAt;

    private Long lastActivity;

    private Long scoredAt;

    private Integer messageCount;
}
