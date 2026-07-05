package com.careeros.domain.job.repository;

import com.careeros.domain.job.dto.JobAdminSearchQuery;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.JobStatus;
import com.careeros.domain.job.entity.RoleCategory;
import java.time.LocalDateTime;
import com.mongodb.MongoCommandException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@Slf4j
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

    /**
     * Atlas Vector Search via $vectorSearch aggregation stage.
     * Requires a Vector Search index named "job_embedding_idx" on the "embedding" field (1024 dims, cosine —
     * must match the embedding model: qwen3-embedding:0.6b).
     * Falls back to empty list if the index does not exist (e.g., local MongoDB without Atlas).
     *
     * Index definition (create once in Atlas UI or mongosh):
     * {
     *   "type": "vectorSearch",
     *   "fields": [{ "type": "vector", "path": "embedding", "numDimensions": 1024, "similarity": "cosine" }]
     * }
     */
    @Override
    public List<Job> findSimilarJobs(List<Double> embedding, String excludeJobId, int limit) {
        if (embedding == null || embedding.isEmpty()) return List.of();
        try {
            Document vectorSearchStage = new Document("$vectorSearch", new Document()
                    .append("index", "job_embedding_idx")
                    .append("path", "embedding")
                    .append("queryVector", embedding)
                    .append("numCandidates", Math.max(limit * 10, 100))
                    .append("limit", limit + 1));  // +1 to account for potential self-match exclusion

            Document matchStage = new Document("$match", new Document()
                    .append("status", "ACTIVE")
                    .append("_id", new Document("$ne", excludeJobId)));

            Document limitStage = new Document("$limit", limit);

            AggregationOperation rawVectorSearch = ctx -> vectorSearchStage;
            AggregationOperation rawMatch = ctx -> matchStage;
            AggregationOperation rawLimit = ctx -> limitStage;

            Aggregation aggregation = Aggregation.newAggregation(rawVectorSearch, rawMatch, rawLimit);
            return mongoTemplate.aggregate(aggregation, "jobs", Job.class).getMappedResults();
        } catch (MongoCommandException e) {
            log.warn("Vector search unavailable (index not found or non-Atlas MongoDB): {}", e.getErrorMessage());
            return List.of();
        } catch (Exception e) {
            log.warn("Vector search failed: {}", e.getMessage());
            return List.of();
        }
    }

    @Override
    public List<Job> findActiveForDiscovery(List<RoleCategory> roleCategories, int limit) {
        Criteria criteria = Criteria.where("status").is(JobStatus.ACTIVE);
        if (roleCategories != null && !roleCategories.isEmpty()) {
            criteria = criteria.and("roleCategory").in(roleCategories);
        } else {
            // "no category filter" (ambiguous candidate -> broad scan fallback) must still
            // exclude jobs whose own role never classified — UNKNOWN means "we don't know if
            // this is relevant," never "broadly relevant to everyone."
            criteria = criteria.and("roleCategory").ne(RoleCategory.UNKNOWN);
        }
        Query q = Query.query(criteria)
                .with(Sort.by(Sort.Direction.DESC, "createdAt"))
                .limit(limit);
        return mongoTemplate.find(q, Job.class);
    }

    @Override
    public List<Job> findActiveCreatedSince(LocalDateTime since) {
        Query q = Query.query(
                Criteria.where("status").is(JobStatus.ACTIVE)
                        .and("createdAt").gte(since));
        q.with(Sort.by(Sort.Direction.DESC, "createdAt"));
        return mongoTemplate.find(q, Job.class);
    }

    @Override
    public List<Job> searchJobsForAdmin(JobAdminSearchQuery query, String lastId, int limit) {
        List<Criteria> criteriaList = new ArrayList<>();

        if (query.status() != null) {
            criteriaList.add(Criteria.where("status").is(query.status()));
        }
        if (query.source() != null && !query.source().isBlank()) {
            criteriaList.add(Criteria.where("source").is(query.source()));
        }
        if (lastId != null && !lastId.isBlank()) {
            criteriaList.add(Criteria.where("_id").lt(lastId));
        }

        Query mongoQuery;
        if (!criteriaList.isEmpty()) {
            Criteria combined = new Criteria().andOperator(criteriaList.toArray(new Criteria[0]));
            mongoQuery = Query.query(combined);
        } else {
            mongoQuery = new Query();
        }

        mongoQuery.with(Sort.by(Sort.Direction.DESC, "_id")).limit(limit);
        return mongoTemplate.find(mongoQuery, Job.class);
    }
}
