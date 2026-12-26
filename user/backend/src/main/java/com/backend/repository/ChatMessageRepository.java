package com.backend.repository;

import com.backend.entity.ChatMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {

    List<ChatMessageEntity> findBySessionIdOrderByOrderIndexAsc(String sessionId);

    long deleteBySessionId(String sessionId);
}
