package com.careeros.domain.candidate.repository;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.job.entity.RoleCategory;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MongoCandidateGraphRepository implements CandidateGraphRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public CandidateGraph save(CandidateGraph graph) {
        return mongoTemplate.save(graph);
    }

    @Override
    public Optional<CandidateGraph> findByUserId(Long userId) {
        Query q = Query.query(Criteria.where("userId").is(userId));
        return Optional.ofNullable(mongoTemplate.findOne(q, CandidateGraph.class));
    }

    @Override
    public CandidateGraph getByUserIdOrThrow(Long userId) {
        return findByUserId(userId)
                .orElseThrow(() -> new DomainException(ErrorCode.CANDIDATE_NOT_FOUND));
    }

    @Override
    public List<Long> findAllReadyUserIds() {
        Query q = Query.query(Criteria.where("status").is(GraphStatus.READY));
        q.fields().include("userId");
        return mongoTemplate.find(q, CandidateGraph.class).stream()
                .map(CandidateGraph::getUserId)
                .toList();
    }

    @Override
    public List<Long> findReadyUserIdsForDiscovery(RoleCategory roleCategory, double minFitScore, int limit) {
        Criteria criteria = Criteria.where("status").is(GraphStatus.READY);
        if (roleCategory != null) {
            criteria = criteria.and("roleFits").elemMatch(
                    Criteria.where("roleCategory").is(roleCategory.name())
                            .and("fitScore").gte(minFitScore));
        }
        Query q = Query.query(criteria)
                .with(Sort.by(Sort.Direction.DESC, "updatedAt"))
                .limit(limit);
        q.fields().include("userId");
        return mongoTemplate.find(q, CandidateGraph.class).stream()
                .map(CandidateGraph::getUserId)
                .toList();
    }
}
