package com.backend.admin.repository;

import com.backend.admin.document.AdminAuditLogDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AdminAuditLogRepository extends MongoRepository<AdminAuditLogDocument, String> {
}
