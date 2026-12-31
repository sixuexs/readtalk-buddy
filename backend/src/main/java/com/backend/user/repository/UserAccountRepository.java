package com.backend.user.repository;

import com.backend.user.document.UserAccountDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserAccountRepository extends MongoRepository<UserAccountDocument, Long> {

    Optional<UserAccountDocument> findByUsername(String username);

    boolean existsByUsername(String username);
}
