package com.backend.notification.repository;

import com.backend.notification.document.NotificationDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends MongoRepository<NotificationDocument, String> {

    List<NotificationDocument> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<NotificationDocument> findByUserIdAndReadFalseOrderByCreatedAtDesc(Long userId);

    Optional<NotificationDocument> findByIdAndUserId(String id, Long userId);

    long countByUserIdAndReadFalse(Long userId);
}
