package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.JobDto;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.ApplyClick;
import com.careeros.domain.job.entity.Job;
import com.careeros.domain.job.entity.SavedJob;
import com.careeros.domain.job.event.ApplyClickedEvent;
import com.careeros.domain.job.repository.ApplyClickRepository;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.job.repository.SavedJobRepository;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.ai.EmbeddingClient;
import com.careeros.global.common.CursorEncoder;
import com.careeros.global.common.CursorResponse;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class JobServiceImpl implements JobService {

    private final JobRepository jobRepository;
    private final SavedJobRepository savedJobRepository;
    private final ApplyClickRepository applyClickRepository;
    private final MatchRepository matchRepository;
    private final JobEmbeddingService jobEmbeddingService;
    private final EmbeddingClient embeddingClient;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public CursorResponse<JobDto.SearchItem> searchJobs(JobSearchQuery query, String cursor) {
        if (query.semantic() && query.keyword() != null && !query.keyword().isBlank()) {
            return searchJobsSemantic(query, cursor);
        }

        String lastId = decodeCursorLastId(cursor);

        int fetchSize = query.size() + 1;
        List<Job> jobs = jobRepository.searchJobs(query, lastId, fetchSize);

        boolean hasNext = jobs.size() > query.size();
        List<Job> page = hasNext ? jobs.subList(0, query.size()) : jobs;

        Map<String, Integer> matchScoreByJobId = buildMatchScoreMap(query.userId(), page);

        List<JobDto.SearchItem> items = page.stream()
                .map(j -> toSearchItem(j, matchScoreByJobId))
                .toList();

        String nextCursor = hasNext ? CursorEncoder.encode(page.get(page.size() - 1).getId()) : null;
        return CursorResponse.of(items, nextCursor);
    }

    private CursorResponse<JobDto.SearchItem> searchJobsSemantic(JobSearchQuery query, String cursor) {
        String lastId = decodeCursorLastId(cursor);

        List<Job> jobs;
        try {
            List<Double> embedding = embeddingClient.embed(query.keyword());
            jobs = jobRepository.findSimilarJobs(embedding, null, query.size() + 1);
            // ponytail: cursor-filtering by lastId for vector results (no native cursor support in $vectorSearch)
            if (lastId != null) {
                final String id = lastId;
                jobs = jobs.stream().dropWhile(j -> !j.getId().equals(id)).skip(1).toList();
            }
        } catch (Exception e) {
            log.warn("Semantic search embedding failed, falling back to text search: {}", e.getMessage());
            jobs = jobRepository.searchJobs(query, lastId, query.size() + 1);
        }

        boolean hasNext = jobs.size() > query.size();
        List<Job> page = hasNext ? jobs.subList(0, query.size()) : jobs;
        Map<String, Integer> matchScoreByJobId = buildMatchScoreMap(query.userId(), page);

        List<JobDto.SearchItem> items = page.stream()
                .map(j -> toSearchItem(j, matchScoreByJobId))
                .toList();

        String nextCursor = hasNext ? CursorEncoder.encode(page.get(page.size() - 1).getId()) : null;
        return CursorResponse.of(items, nextCursor);
    }

    private JobDto.SearchItem toSearchItem(Job j, Map<String, Integer> matchScoreByJobId) {
        return new JobDto.SearchItem(
                j.getId(), j.getTitle(), j.getCompanyName(), j.getCountry(),
                j.getRemoteType() != null ? j.getRemoteType().name() : null,
                j.getEmploymentType() != null ? j.getEmploymentType().name() : null,
                j.getSource() != null ? j.getSource().name() : null,
                matchScoreByJobId.get(j.getId()),
                j.hasApplyUrl(),
                j.getPostedAt()
        );
    }

    @Override
    public JobDto.DetailResponse getJob(String jobId, Long userId) {
        Job job = jobRepository.getByIdOrThrow(jobId);

        Integer matchScore = null;
        if (userId != null) {
            matchScore = matchRepository.findByUserIdAndJobId(userId, jobId)
                    .map(m -> (int) Math.round(m.getScore()))
                    .orElse(null);
        }

        List<JobDto.SkillItem> required = job.getRequiredSkills().stream()
                .map(s -> new JobDto.SkillItem(s.getSkillName(), s.getWeight()))
                .toList();
        List<JobDto.SkillItem> preferred = job.getPreferredSkills().stream()
                .map(s -> new JobDto.SkillItem(s.getSkillName(), s.getWeight()))
                .toList();

        return new JobDto.DetailResponse(
                job.getId(), job.getTitle(),
                new JobDto.CompanyInfo(job.getCompanyName()),
                job.getDescription(), required, preferred,
                job.getCountry(),
                job.getRemoteType() != null ? job.getRemoteType().name() : null,
                job.getEmploymentType() != null ? job.getEmploymentType().name() : null,
                job.getExperienceLevel() != null ? job.getExperienceLevel().name() : null,
                job.getRoleCategory() != null ? job.getRoleCategory().name() : null,
                job.getSource() != null ? job.getSource().name() : null,
                job.getApplyUrl()
        );
    }

    @Override
    public JobDto.ApplyClickResponse recordApplyClick(String jobId, Long userId) {
        Job job = jobRepository.getByIdOrThrow(jobId);
        job.assertActive();
        applyClickRepository.save(ApplyClick.of(userId, jobId, job.getApplyUrl()));
        eventPublisher.publishEvent(new ApplyClickedEvent(userId, jobId));
        return new JobDto.ApplyClickResponse(job.getId(), job.getApplyUrl());
    }

    @Override
    public void saveJob(String jobId, Long userId) {
        jobRepository.getByIdOrThrow(jobId);
        if (savedJobRepository.findByUserIdAndJobId(userId, jobId).isPresent()) {
            throw new DomainException(ErrorCode.SAVED_JOB_ALREADY_EXISTS);
        }
        savedJobRepository.save(SavedJob.of(userId, jobId));
    }

    @Override
    public void unsaveJob(String jobId, Long userId) {
        SavedJob saved = savedJobRepository.findByUserIdAndJobId(userId, jobId)
                .orElseThrow(() -> new DomainException(ErrorCode.SAVED_JOB_NOT_FOUND));
        savedJobRepository.delete(saved);
    }

    @Override
    public CursorResponse<JobDto.SearchItem> getSavedJobs(Long userId, String cursor, int size) {
        String lastId = decodeCursorLastId(cursor);
        List<SavedJob> page = savedJobRepository.findByUserIdWithCursor(userId, lastId, size + 1);
        boolean hasNext = page.size() > size;
        List<SavedJob> saved = hasNext ? page.subList(0, size) : page;

        List<String> savedIds = saved.stream().map(SavedJob::getJobId).toList();
        if (savedIds.isEmpty()) return CursorResponse.of(List.of(), null);

        Map<String, Job> jobMap = jobRepository.findByIds(savedIds).stream()
                .collect(Collectors.toMap(Job::getId, j -> j));
        Map<String, Integer> matchScoreByJobId = matchRepository.findByUserIdAndJobIdIn(userId, savedIds).stream()
                .filter(m -> !m.isStale())
                .collect(Collectors.toMap(Match::getJobId, m -> (int) Math.round(m.getScore()), (a, b) -> a));

        List<JobDto.SearchItem> items = savedIds.stream()
                .map(jobMap::get)
                .filter(Objects::nonNull)
                .map(j -> toSearchItem(j, matchScoreByJobId))
                .toList();

        String nextCursor = hasNext ? CursorEncoder.encode(saved.get(saved.size() - 1).getId()) : null;
        return CursorResponse.of(items, nextCursor);
    }

    @Override
    public List<JobDto.SearchItem> findSimilarJobs(String jobId, Long userId, int limit) {
        List<Job> similar = jobEmbeddingService.findSimilar(jobId, limit);
        Map<String, Integer> matchScoreByJobId = buildMatchScoreMap(userId, similar);
        return similar.stream()
                .map(j -> toSearchItem(j, matchScoreByJobId))
                .toList();
    }

    private String decodeCursorLastId(String cursor) {
        if (cursor == null || cursor.isBlank()) return null;
        try {
            return CursorEncoder.decode(cursor).lastId();
        } catch (Exception e) {
            log.debug("Invalid cursor ignored: {}", cursor);
            return null;
        }
    }

    private Map<String, Integer> buildMatchScoreMap(Long userId, List<Job> jobs) {
        if (userId == null || jobs.isEmpty()) return Map.of();
        List<String> jobIds = jobs.stream().map(Job::getId).toList();
        return matchRepository.findByUserIdAndJobIdIn(userId, jobIds).stream()
                .filter(m -> !m.isStale())
                .collect(Collectors.toMap(Match::getJobId, m -> (int) Math.round(m.getScore()), (a, b) -> a));
    }

    @Override
    public CursorResponse<JobDto.AdminJobItem> searchJobsForAdmin(com.careeros.domain.job.dto.JobAdminSearchQuery query) {
        com.careeros.global.common.CursorRequest cursorRequest = query.cursorRequest();
        String lastId = decodeCursorLastId(cursorRequest.cursor());

        int fetchSize = cursorRequest.size() + 1;
        List<Job> jobs = jobRepository.searchJobsForAdmin(query, lastId, fetchSize);

        boolean hasNext = jobs.size() > cursorRequest.size();
        List<Job> page = hasNext ? jobs.subList(0, cursorRequest.size()) : jobs;

        List<JobDto.AdminJobItem> items = page.stream()
                .map(j -> new JobDto.AdminJobItem(
                        j.getId(), j.getTitle(), j.getCompanyName(), j.getCountry(),
                        j.getSource() != null ? j.getSource().name() : null,
                        j.getStatus() != null ? j.getStatus().name() : null,
                        j.getPostedAt(), j.getCreatedAt()))
                .toList();

        String nextCursor = hasNext ? CursorEncoder.encode(page.get(page.size() - 1).getId()) : null;
        return CursorResponse.of(items, nextCursor);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public JobDto.AdminJobItem updateJobStatus(String jobId, com.careeros.domain.job.entity.JobStatus status) {
        Job job = jobRepository.getByIdOrThrow(jobId);
        com.careeros.domain.job.entity.JobStatus oldStatus = job.getStatus();
        job.changeStatus(status);
        Job saved = jobRepository.save(job);

        if (status == com.careeros.domain.job.entity.JobStatus.EXPIRED && oldStatus != com.careeros.domain.job.entity.JobStatus.EXPIRED) {
            eventPublisher.publishEvent(new com.careeros.domain.job.event.JobExpiredEvent(saved.getId(), saved.getSource() != null ? saved.getSource().name() : null));
        } else if (status == com.careeros.domain.job.entity.JobStatus.ACTIVE && oldStatus != com.careeros.domain.job.entity.JobStatus.ACTIVE) {
            eventPublisher.publishEvent(new com.careeros.domain.job.event.JobNormalizedEvent(saved.getId(), saved.getRawJobId(), saved.getSource() != null ? saved.getSource().name() : null));
        }

        return new JobDto.AdminJobItem(
                saved.getId(), saved.getTitle(), saved.getCompanyName(), saved.getCountry(),
                saved.getSource() != null ? saved.getSource().name() : null,
                saved.getStatus() != null ? saved.getStatus().name() : null,
                saved.getPostedAt(), saved.getCreatedAt()
        );
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public JobDto.AdminJobItem createJob(JobDto.CreateJobRequest req) {
        com.careeros.domain.job.entity.RoleCategory roleCategory = parseEnum(
                com.careeros.domain.job.entity.RoleCategory.class, req.roleCategory(),
                com.careeros.domain.job.entity.RoleCategory.UNKNOWN);
        com.careeros.domain.job.entity.RemoteType remoteType = parseEnum(
                com.careeros.domain.job.entity.RemoteType.class, req.remoteType(),
                com.careeros.domain.job.entity.RemoteType.UNKNOWN);
        com.careeros.domain.job.entity.EmploymentType employmentType = parseEnum(
                com.careeros.domain.job.entity.EmploymentType.class, req.employmentType(),
                com.careeros.domain.job.entity.EmploymentType.UNKNOWN);
        com.careeros.domain.job.entity.ExperienceLevel experienceLevel = parseEnum(
                com.careeros.domain.job.entity.ExperienceLevel.class, req.experienceLevel(),
                com.careeros.domain.job.entity.ExperienceLevel.UNKNOWN);

        Job job = Job.createManual(req.title(), req.companyName(), req.description(),
                req.applyUrl(), roleCategory, req.country(),
                remoteType, employmentType, experienceLevel,
                List.of(), List.of());
        Job saved = jobRepository.save(job);
        eventPublisher.publishEvent(new com.careeros.domain.job.event.JobNormalizedEvent(
                saved.getId(), null, com.careeros.domain.job.entity.JobSource.MANUAL.name()));
        return new JobDto.AdminJobItem(
                saved.getId(), saved.getTitle(), saved.getCompanyName(), saved.getCountry(),
                com.careeros.domain.job.entity.JobSource.MANUAL.name(),
                saved.getStatus().name(), null, saved.getCreatedAt()
        );
    }

    private <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) return fallback;
        try { return Enum.valueOf(type, value.toUpperCase()); } catch (IllegalArgumentException e) { return fallback; }
    }
}
