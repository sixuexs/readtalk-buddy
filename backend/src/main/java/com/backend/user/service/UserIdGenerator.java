package com.backend.user.service;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * 用户自增 ID 生成器（MongoDB counters 集合，$inc 原子自增）。
 */
@Component
public class UserIdGenerator {

    private static final String COUNTERS = "counters";
    private static final String KEY = "user_account";

    private final MongoTemplate mongoTemplate;

    public UserIdGenerator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /** 取下一个用户 ID。 */
    public long nextId() {
        org.bson.Document doc = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(KEY)),
                new Update().inc("seq", 1),
                FindAndModifyOptions.options().returnNew(true).upsert(true),
                org.bson.Document.class,
                COUNTERS);
        if (doc == null || !(doc.get("seq") instanceof Number n)) {
            throw new IllegalStateException("用户 ID 序列生成失败");
        }
        return n.longValue();
    }

    /** 保证序列值不小于指定值（启动时对齐已有账号 / 演示账号）。 */
    public void ensureAtLeast(long value) {
        org.bson.Document doc = mongoTemplate.findById(KEY, org.bson.Document.class, COUNTERS);
        long current = doc != null && doc.get("seq") instanceof Number n ? n.longValue() : 0L;
        if (current >= value) {
            return;
        }
        mongoTemplate.upsert(Query.query(Criteria.where("_id").is(KEY)),
                new Update().set("seq", value), COUNTERS);
    }
}
