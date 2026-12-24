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

// 虚拟人物（破冰分析时可选为"对方名片"）
@Entity
@Table(name = "virtual_character")
@Getter
@Setter
@NoArgsConstructor
public class VirtualCharacterEntity {

    @Id
    private String id;

    private String name;

    private String personality;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "virtual_character_interests", joinColumns = @JoinColumn(name = "character_id"))
    @Column(name = "interest")
    private List<String> interests = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "virtual_character_labels", joinColumns = @JoinColumn(name = "character_id"))
    @Column(name = "label")
    private List<String> labels = new ArrayList<>();

    @Lob
    private String description;
}
