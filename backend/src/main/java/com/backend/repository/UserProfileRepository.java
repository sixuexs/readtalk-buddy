package com.backend.repository;

import com.backend.document.UserProfileDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProfileRepository extends MongoRepository<UserProfileDocument, String> {

    /** 按用户ID查找画像（当前用户由登录上下文 / token 决定，不再有单用户默认文档） */
    Optional<UserProfileDocument> findByUserId(Long userId);
}
