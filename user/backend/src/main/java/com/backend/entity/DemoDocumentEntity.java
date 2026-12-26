package com.backend.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// 演示文档表：存训练计划（plan_current）与周报列表（reports）等聚合 JSON
@Entity
@Table(name = "demo_document")
@Getter
@Setter
@NoArgsConstructor
public class DemoDocumentEntity {

    @Id
    private String docKey;

    @Lob
    private String content;
}
