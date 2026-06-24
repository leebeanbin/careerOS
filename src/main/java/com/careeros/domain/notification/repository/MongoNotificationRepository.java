package com.careeros.domain.notification.repository;

import com.careeros.domain.notification.entity.Notification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoNotificationRepository implements NotificationRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Notification save(Notification notification) {
        return mongoTemplate.save(notification);
    }

    @Override
    public Optional<Notification> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, Notification.class));
    }

    @Override
    public List<Notification> findByUserIdUnreadFirst(Long userId, String lastId, int limit) {
        Criteria criteria = Criteria.where("userId").is(userId);
        if (lastId != null) {
            criteria = criteria.and("_id").lt(lastId);
        }
        return mongoTemplate.find(
                Query.query(criteria)
                        .with(Sort.by(Sort.Order.asc("read"), Sort.Order.desc("createdAt")))
                        .limit(limit),
                Notification.class);
    }

    @Override
    public void markAllReadByUserId(Long userId) {
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("userId").is(userId).and("read").is(false)),
                new Update().set("read", true),
                Notification.class);
    }

    @Override
    public void deleteById(String id) {
        mongoTemplate.remove(Query.query(Criteria.where("_id").is(id)), Notification.class);
    }
}
