package com.careeros.domain.resume.repository;

import com.careeros.domain.resume.entity.Resume;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoResumeRepository implements ResumeRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Resume save(Resume resume) {
        return mongoTemplate.save(resume);
    }

    @Override
    public Optional<Resume> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, Resume.class));
    }

    @Override
    public Resume getByIdOrThrow(String id) {
        return findById(id).orElseThrow(() -> new DomainException(ErrorCode.RESUME_NOT_FOUND));
    }

    @Override
    public List<Resume> findAllByUserId(Long userId) {
        Query q = Query.query(Criteria.where("userId").is(userId));
        return mongoTemplate.find(q, Resume.class);
    }

    @Override
    public Optional<Resume> findActiveByUserId(Long userId) {
        Query q = Query.query(Criteria.where("userId").is(userId).and("active").is(true));
        return Optional.ofNullable(mongoTemplate.findOne(q, Resume.class));
    }

    @Override
    public List<Resume> findAllActiveByUserIdExcept(Long userId, String excludeResumeId) {
        Query q = Query.query(
                Criteria.where("userId").is(userId)
                        .and("active").is(true)
                        .and("_id").ne(excludeResumeId));
        return mongoTemplate.find(q, Resume.class);
    }

    @Override
    public void deactivateAllByUserIdExcept(Long userId, String excludeResumeId) {
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("userId").is(userId)
                        .and("active").is(true)
                        .and("_id").ne(excludeResumeId)),
                new Update().set("active", false),
                Resume.class);
    }

    @Override
    public int countByUserId(Long userId) {
        return (int) mongoTemplate.count(Query.query(Criteria.where("userId").is(userId)), Resume.class);
    }

    @Override
    public void delete(Resume resume) {
        mongoTemplate.remove(resume);
    }
}
