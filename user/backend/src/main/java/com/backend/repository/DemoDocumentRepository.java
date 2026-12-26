package com.backend.repository;

import com.backend.entity.DemoDocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DemoDocumentRepository extends JpaRepository<DemoDocumentEntity, String> {
}
