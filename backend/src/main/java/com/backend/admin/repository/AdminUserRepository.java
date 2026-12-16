package com.backend.admin.repository;

import com.backend.admin.document.AdminUserDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AdminUserRepository extends MongoRepository<AdminUserDocument, String> {

    Optional<AdminUserDocument> findByUsername(String username);
}
