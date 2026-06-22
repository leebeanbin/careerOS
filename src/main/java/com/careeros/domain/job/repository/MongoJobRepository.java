package com.careeros.domain.job.repository;

import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoJobRepository implements JobRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public Job save(Job job) {
        return mongoTemplate.save(job);
    }

    @Override
    public Optional<Job> findById(String id) {
        return Optional.ofNullable(mongoTemplate.findById(id, Job.class));
    }

    @Override
    public List<Job> findByIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), Job.class);
    }

    @Override
    public List<Job> findByStatus(JobStatus status) {
        return mongoTemplate.find(Query.query(Criteria.where("status").is(status)), Job.class);
    }

    @Override
    public List<Job> searchJobs(JobSearchQuery query, String lastId, int limit) {
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("status").is(JobStatus.ACTIVE));

        if (query.keyword() != null && !query.keyword().isBlank()) {
            String keyword = query.keyword().trim();
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("title").regex(keyword, "i"),
                    Criteria.where("companyName").regex(keyword, "i"),
                    Criteria.where("description").regex(keyword, "i")
            ));
        }
        if (query.country() != null && !query.country().isBlank()) {
            criteriaList.add(Criteria.where("country").is(query.country()));
        }
        if (query.roleCategory() != null) {
            criteriaList.add(Criteria.where("roleCategory").is(query.roleCategory()));
        }
        if (query.employmentType() != null) {
            criteriaList.add(Criteria.where("employmentType").is(query.employmentType()));
        }
        if (query.remoteType() != null) {
            criteriaList.add(Criteria.where("remoteType").is(query.remoteType()));
        }
        if (query.experienceLevel() != null) {
            criteriaList.add(Criteria.where("experienceLevel").is(query.experienceLevel()));
        }
        if (query.source() != null && !query.source().isBlank()) {
            criteriaList.add(Criteria.where("source").is(query.source()));
        }
        if (query.skill() != null && !query.skill().isBlank()) {
            criteriaList.add(Criteria.where("requiredSkills.skillName").regex(query.skill(), "i"));
        }
        if (lastId != null && !lastId.isBlank()) {
            criteriaList.add(Criteria.where("_id").lt(lastId));
        }

        Criteria combined = new Criteria().andOperator(criteriaList.toArray(new Criteria[0]));
        Query mongoQuery = Query.query(combined)
                .with(Sort.by(Sort.Direction.DESC, "_id"))
                .limit(limit);

        return mongoTemplate.find(mongoQuery, Job.class);
    }

    @Override
    public Optional<Job> findBySourceAndSourceJobId(String source, String sourceJobId) {
        return Optional.ofNullable(mongoTemplate.findOne(
                Query.query(Criteria.where("source").is(source).and("sourceJobId").is(sourceJobId)),
                Job.class));
    }
}
