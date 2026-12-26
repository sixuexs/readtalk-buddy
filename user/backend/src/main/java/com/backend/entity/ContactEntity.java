package com.backend.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

// 关系图谱联系人（书友）
@Entity
@Table(name = "contact")
@Getter
@Setter
@NoArgsConstructor
public class ContactEntity {

    @Id
    private String id;

    private String name;

    private String relationType;

    private String category;

    private Integer intimacyScore;

    private String personality;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "contact_interests", joinColumns = @JoinColumn(name = "contact_id"))
    @Column(name = "interest")
    private List<String> interests = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "contact_labels", joinColumns = @JoinColumn(name = "contact_id"))
    @Column(name = "label")
    private List<String> labels = new ArrayList<>();

    private String avatarUrl;

    // 备注：如“大学室友，常一起运动”
    private String note;

    private Integer lastContactDays;

    private Boolean warningDismissed;

    private Long createdAt;
}
