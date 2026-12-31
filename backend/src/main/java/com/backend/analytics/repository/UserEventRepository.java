package com.backend.analytics.repository;

import com.backend.analytics.document.UserEventDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface UserEventRepository extends MongoRepository<UserEventDocument, String> {

    /** 指定时间之后的事件，按时间正序（总览/活跃趋势用）。 */
    List<UserEventDocument> findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(LocalDateTime since);

    /** 全量事件，按时间正序（留存/内容统计用，演示级数据量）。 */
    List<UserEventDocument> findAllByOrderByCreatedAtAsc();

    /** 指定用户集合的事件，按时间正序（漏斗用）。 */
    List<UserEventDocument> findByUserIdInOrderByCreatedAtAsc(Collection<Long> userIds);

    /** 指定事件类型，按时间正序（留存/内容回访用）。 */
    List<UserEventDocument> findByEventOrderByCreatedAtAsc(String event);
}
