package com.backend.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// 用户档案 + 能力画像配置（聚合指标由评分会话实时计算，这里只存基础信息与 AI 文案）
@Entity
@Table(name = "user_profile")
@Getter
@Setter
@NoArgsConstructor
public class UserProfileEntity {

    @Id
    private Integer userId;

    private String displayName;

    @Lob
    private String biography;

    private String status;

    private String avatar;

    private String personality;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_interests", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "interest")
    private List<String> interests = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_labels", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "label")
    private List<String> labels = new ArrayList<>();

    @Lob
    private String assessment;

    @Lob
    private String topStrengthsJson;

    @Lob
    private String topWeaknessesJson;

    @Lob
    private String improvementPlan;

    @Lob
    private String weeklyGoalsJson;

    @Lob
    private String weeklyGoalsStatusJson;

    @Lob
    private String weeklyGoalSubmissionsJson;

    @Lob
    private String badgesJson;
}
