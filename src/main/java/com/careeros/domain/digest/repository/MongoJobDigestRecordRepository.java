package com.careeros.domain.digest.repository;

import com.careeros.domain.digest.entity.JobDigestRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
@RequiredArgsConstructor
public class MongoJobDigestRecordRepository implements JobDigestRecordRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public boolean existsByJobIdAndDigestDate(String jobId, LocalDate digestDate) {
        Query q = Query.query(
                Criteria.where("jobId").is(jobId).and("digestDate").is(digestDate));
        return mongoTemplate.exists(q, JobDigestRecord.class);
    }

    @Override
    public Set<String> findSentJobIds(Collection<String> jobIds, LocalDate digestDate) {
        Query q = Query.query(Criteria.where("jobId").in(jobIds).and("digestDate").is(digestDate));
        q.fields().include("jobId");
        return mongoTemplate.find(q, JobDigestRecord.class).stream()
                .map(JobDigestRecord::getJobId)
                .collect(Collectors.toSet());
    }

    @Override
    public JobDigestRecord save(JobDigestRecord record) {
        return mongoTemplate.save(record);
    }
}
