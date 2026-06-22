# CareerOS Service Pseudocode and Implementation Detail v1.0

This document gives implementation-level pseudocode for core services.

## 1. ResumeServiceImpl.uploadResume

```java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class ResumeServiceImpl implements ResumeService {

    private final ResumeRepository resumeRepository;
    private final FileStorage fileStorage;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public ResumeDto.UploadResponse uploadResume(Long userId, MultipartFile file) {
        validatePdf(file);
        StoredFile storedFile = fileStorage.store(userId, file);

        Resume resume = Resume.uploaded(
            userId,
            file.getOriginalFilename(),
            storedFile.getFileKey(),
            file.getSize()
        );

        Resume saved = resumeRepository.save(resume);
        eventPublisher.publishEvent(new ResumeUploadedEvent(userId, saved.getId()));

        return ResumeDto.UploadResponse.from(saved);
    }
}
```

Key rules:

- Validation before storage.
- Storage before DB save.
- Event after DB state exists.
- No AI call in upload request.

## 2. ResumeAnalysisServiceImpl.analyze

```java
@Transactional
@DistributedLock(key = "'lock:resume-analysis:' + #userId + ':' + #resumeId")
public void analyze(Long userId, String resumeId) {
    Resume resume = resumeRepository.getByUserIdAndIdOrThrow(userId, resumeId);

    if (resume.isAnalyzed()) {
        return;
    }

    try {
        resume.markAnalyzing();
        resumeRepository.save(resume);
        eventPublisher.publishEvent(new ResumeAnalysisStartedEvent(userId, resumeId));

        ExtractedText text = pdfTextExtractor.extract(resume.getFileKey());
        if (text.requiresOcr()) {
            text = ocrTextExtractor.extract(resume.getFileKey());
        }

        ResumeAnalysisResult result = aiResumeExtractor.extract(text);
        resumeAnalysisValidator.validate(result);

        resume.markAnalyzed(result);
        resumeRepository.save(resume);

        eventPublisher.publishEvent(new ResumeAnalyzedEvent(userId, resumeId));
    } catch (Exception e) {
        resume.markFailed(e.getMessage());
        resumeRepository.save(resume);
        eventPublisher.publishEvent(new ResumeAnalysisFailedEvent(userId, resumeId, e.getMessage()));
    }
}
```

## 3. CandidateGraphBuilder.rebuild

```java
public CandidateGraph rebuild(Long userId) {
    List<Resume> analyzedResumes = resumeRepository.findAnalyzedByUserId(userId);
    List<GithubRepositoryAnalysis> githubAnalyses = githubRepository.findAnalyzedByUserId(userId);
    CandidatePreference preference = candidatePreferenceRepository.findByUserId(userId)
        .orElse(CandidatePreference.defaultPreference());

    EvidenceSet evidenceSet = EvidenceSet.merge(analyzedResumes, githubAnalyses);
    SkillProfile skillProfile = skillProfileBuilder.build(evidenceSet);
    ProjectProfile projectProfile = projectProfileBuilder.build(evidenceSet);
    RoleFitProfile roleFitProfile = roleFitClassifier.classify(skillProfile, projectProfile);

    // NOTE: Candidate embedding generation (for vector search) is a Phase 2 feature.
    // MVP: rebuild graph without embedding. Add embeddingService call after Atlas Vector Search is configured.

    return CandidateGraph.createNextVersion(
        userId,
        skillProfile,
        projectProfile,
        roleFitProfile,
        preference
    );
}
```

## 4. GithubAnalysisServiceImpl.analyzeRepository

```java
public GithubRepositoryAnalysis analyzeRepository(Long userId, GithubRepository repo) {
    RepositorySnapshot snapshot = githubClient.fetchSnapshot(repo);
    String contentHash = snapshot.contentHash();

    Optional<GithubRepositoryAnalysis> existing =
        repository.findByUserIdAndRepoId(userId, repo.getGithubRepoId());

    if (existing.isPresent() && existing.get().hasSameHash(contentHash)) {
        return existing.get().markSkipped();
    }

    List<SkillEvidence> evidence = new ArrayList<>();
    evidence.addAll(dependencyAnalyzer.analyze(snapshot.dependencyFiles()));
    evidence.addAll(dockerAnalyzer.analyze(snapshot.dockerFiles()));
    evidence.addAll(workflowAnalyzer.analyze(snapshot.workflowFiles()));
    evidence.addAll(readmeAnalyzer.analyze(snapshot.readme()));

    GithubRepositoryAnalysis analysis = GithubRepositoryAnalysis.analyzed(
        userId,
        repo,
        contentHash,
        evidence
    );

    return repository.save(analysis);
}
```

## 4b. GithubServiceImpl.sync

```java
@Transactional
@DistributedLock(key = "'lock:github-sync:' + #userId")
public GithubDto.SyncResponse sync(Long userId) {
    GithubProfile profile = githubProfileRepository.getByUserIdOrThrow(userId);

    // 1. Create sync status record immediately — syncId returned to client for polling
    GithubSyncStatus syncStatus = githubSyncStatusRepository.save(
        GithubSyncStatus.queued(userId)
    );
    String syncId = syncStatus.getId();

    // 2. Enqueue message carrying syncId so worker can update status
    redisQueueConsumer.push("queue:github-sync",
        new GithubSyncMessage(MDC.get("traceId"), userId, syncId));

    return GithubDto.SyncResponse.of(syncId, "QUEUED");
}
```

Worker picks up `GithubSyncMessage` and calls:

```java
// GithubSyncWorker.process(GithubSyncMessage msg)
githubSyncStatusRepository.update(msg.syncId(), status = IN_PROGRESS);

List<GithubRepository> repos = githubClient.fetchRepositories(profile);
List<GithubRepository> filtered = repositoryFilter.filter(repos);

int analyzed = 0; int skipped = 0; int failed = 0;
for (GithubRepository repo : filtered) {
    try {
        GithubRepositoryAnalysis result = githubAnalysisService.analyzeRepository(userId, repo);
        if (result.isSkipped()) skipped++; else analyzed++;
    } catch (Exception e) {
        failed++;
        log.warn("Repo analysis failed: repo={} - {}", repo.getFullName(), e.getMessage());
    }
}

githubSyncStatusRepository.update(msg.syncId(), COMPLETED, analyzed, skipped, failed);
eventPublisher.publishEvent(new GithubSyncedEvent(msg.syncId(), userId, analyzed, skipped));
candidateGraphBuilder.rebuild(userId);
```

Key rules:
- `GithubSyncStatus` is created **before** enqueueing — syncId is always resolvable via `GET /api/v1/github/sync/{syncId}`.
- Lock prevents concurrent syncs for the same user.
- Individual repo failures do not fail the entire sync — they increment `failedCount`.
- `GithubSyncStartedEvent` is replaced by the `GithubSyncStatus(QUEUED)` record creation.

## 5. JobCollectionServiceImpl.run

```java
@Transactional
@DistributedLock(key = "'lock:collector:' + #source")
public CollectorDto.RunResponse run(JobSource source, boolean force) {
    CollectionRun run = collectionRunRepository.save(CollectionRun.started(source));
    eventPublisher.publishEvent(new JobCollectionStartedEvent(run.getId(), source));

    try {
        JobCollector collector = collectors.stream()
            .filter(c -> c.supports(source))
            .findFirst()
            .orElseThrow(() -> new DomainException(ErrorCode.JOB_SOURCE_NOT_SUPPORTED));

        CollectionResult result = collector.collect(new JobCollectionRequest(source, force));

        int created = 0;
        int updated = 0;
        int skipped = 0;

        for (RawJobPayload payload : result.payloads()) {
            UpsertResult upsert = rawJobRepository.upsert(payload);
            if (upsert.created()) created++;
            else if (upsert.updated()) updated++;
            else skipped++;

            if (upsert.created() || upsert.updated()) {
                eventPublisher.publishEvent(new RawJobCollectedEvent(upsert.rawJobId()));
            }
        }

        run.markSuccess(result.payloads().size(), created, updated, skipped);
        collectionRunRepository.save(run);
        return CollectorDto.RunResponse.from(run);
    } catch (Exception e) {
        run.markFailed(e.getMessage());
        collectionRunRepository.save(run);
        throw e;
    }
}
```

## 6. JobNormalizer.normalize

```java
public Job normalize(RawJob rawJob) {
    JobNormalizationResult result;

    try {
        result = aiJobNormalizer.normalize(rawJob);
        jobNormalizationValidator.validate(result);
    } catch (Exception e) {
        return Job.needsReview(rawJob, e.getMessage());
    }

    if (result.confidenceTooLow()) {
        return Job.needsReview(rawJob, "LOW_CONFIDENCE");
    }

    return Job.activeFrom(rawJob, result);
}
```

## 7. MatchCalculator.calculate

```java
public Match calculate(CandidateGraph graph, Job job) {
    SkillScore skillScore = skillMatchScorer.score(graph.skills(), job.requiredSkills(), job.preferredSkills());
    EvidenceScore evidenceScore = evidenceMatchScorer.score(graph.evidence(), job.requiredSkills());
    RoleScore roleScore = roleFitScorer.score(graph.roleFits(), job.roleCategory());
    PreferenceScore preferenceScore = preferenceScorer.score(graph.preferences(), job);
    FreshnessScore freshnessScore = freshnessScorer.score(job.postedAt());

    double total =
        skillScore.value() * 0.45 +     // skill match is the dominant signal
        evidenceScore.value() * 0.25 +  // GitHub evidence quality
        roleScore.value() * 0.15 +      // role category alignment
        preferenceScore.value() * 0.10 + // country, employment type, remote type
        freshnessScore.value() * 0.05;  // recency decay
    // weights sum to 1.00

    MatchStatus status = total > 70 ? MatchStatus.STRONG_MATCH : MatchStatus.CALCULATED;

    Match match = Match.of(
        graph.userId(),
        graph.id(),
        job.id(),
        MatchScore.of(total),
        status,
        ScoreBreakdown.of(skillScore, evidenceScore, roleScore, preferenceScore, freshnessScore),
        skillScore.matchedSkills(),
        skillScore.missingSkills()
    );

    Match saved = matchRepository.save(match);

    eventPublisher.publishEvent(new MatchCalculatedEvent(graph.userId(), saved.getId(), total));

    if (total > 70) {
        eventPublisher.publishEvent(new StrongMatchFoundEvent(graph.userId(), saved.getId(), total));
    }

    return saved;
}
```

Key rules:
- `MatchCalculatedEvent` is always published after a successful save — listeners use this to invalidate `match:user:{userId}:top` cache.
- `StrongMatchFoundEvent` fires additionally when `score > 70` — triggers STRONG_MATCH_FOUND notification.
- Match must be saved before events are published so listeners can load the full Match.

## 8. AdvisorServiceImpl.getDashboard

```java
public AdvisorDto.DashboardResponse getDashboard(Long userId) {
    Optional<AdvisorDto.DashboardResponse> cached = advisorCache.get(userId);
    if (cached.isPresent()) {
        return cached.get();
    }

    CandidateGraph graph = candidateGraphRepository.findActiveByUserId(userId)
        .orElse(null);

    if (graph == null || !graph.isReady()) {
        return AdvisorDto.DashboardResponse.setupRequired();
    }

    List<Match> topMatches = matchRepository.findTopByUserId(userId, 10);
    MarketStats marketStats = marketStatsService.getStats(graph.primaryRoleCategory());
    SkillGapResult skillGaps = skillGapAnalyzer.analyze(graph, topMatches, marketStats);

    // Use the last completed report for AI-generated content (headline, summary, nextActions).
    // Do NOT call advisorReportGenerator.generate() here — that persists to DB and fires
    // AdvisorReportGeneratedEvent → WEEKLY_REPORT_READY notification on every cache miss.
    // Full async report generation is only via POST /advisor/reports (spec 12 §12).
    Optional<AdvisorReport> lastReport = advisorReportRepository.findLatestCompletedByUserId(userId);
    AdvisorDto.DashboardResponse response = lastReport
        .map(r -> AdvisorDto.DashboardResponse.from(r, topMatches, skillGaps))
        .orElseGet(() -> AdvisorDto.DashboardResponse.fromFallback(
            ruleBasedAdvisorFallback.fallback(graph, topMatches, skillGaps), topMatches));

    advisorCache.put(userId, response);
    return response;
}
```

## 9. AdvisorReportGenerator.generate

```java
// domain/advisor/service/AdvisorReportGenerator.java
public AdvisorReport generate(CandidateGraph graph, List<Match> topMatches,
                               SkillGapResult skillGaps, MarketStats marketStats) {
    try {
        AdvisorReportRequest request = AdvisorReportRequest.of(
            graph.userId(),
            graph.primaryRoleCategory(),
            graph.skills(),
            topMatches,
            skillGaps,
            marketStats
        );

        AdvisorReportResult result = aiStructuredExtractor.generateAdvisorReport(request);
        advisorReportValidator.validate(result);

        AdvisorReport report = AdvisorReport.fromAi(graph.userId(), result);
        advisorReportRepository.save(report);
        eventPublisher.publishEvent(new AdvisorReportGeneratedEvent(graph.userId(), report.getId()));
        return report;
    } catch (AiCallException e) {
        log.warn("AdvisorReportGenerator AI failed, using fallback - userId={}", graph.userId(), e);
        return ruleBasedAdvisorFallback.fallback(graph, topMatches, skillGaps);
    }
}
```

## 10. Rule-Based Advisor Fallback

```java
public AdvisorReport fallback(CandidateGraph graph, List<Match> matches, SkillGapResult gaps) {
    String headline = graph.primaryRoleCategory() + " 직무 적합도가 가장 높습니다.";

    List<NextAction> actions = gaps.topPriority().stream()
        .limit(3)
        .map(gap -> NextAction.high(
            gap.skillName() + " 증거를 보강하세요.",
            "최근 추천 공고에서 요구 빈도가 높지만 현재 증거가 약합니다."
        ))
        .toList();

    return AdvisorReport.ruleBased(graph.userId(), headline, actions, matches.size());
}
```

## 11. NotificationService.createNotification

```java
// domain/notification/service/NotificationServiceImpl.java
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;

    @Override
    public Notification createNotification(Long userId, NotificationType type, String referenceId) {
        Notification notification = Notification.create(userId, type, referenceId);
        return notificationRepository.save(notification);
    }

    @Override
    public Notification createNotification(Long userId, NotificationType type) {
        return createNotification(userId, type, null);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationDto.ListResponse list(Long userId, CursorRequest cursor) {
        List<NotificationDto.NotificationItem> items =
            notificationRepository.findByUserIdWithCursor(userId, cursor).stream()
                .map(NotificationDto.NotificationItem::from)
                .toList();
        return new NotificationDto.ListResponse(items, cursor.nextCursor(items), !items.isEmpty());
    }

    @Override
    public void markRead(Long userId, String notificationId) {
        Notification notification = notificationRepository.getByIdOrThrow(notificationId);
        notification.markRead(userId);   // throws FORBIDDEN if userId mismatch
        notificationRepository.save(notification);
    }
}
```

## 12. TaxonomyService.findSkillByAlias

```java
// domain/taxonomy/service/TaxonomyServiceImpl.java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaxonomyServiceImpl implements TaxonomyService {

    private final SkillTaxonomyRepository skillTaxonomyRepository;
    private final RoleTaxonomyRepository roleTaxonomyRepository;

    @Override
    public Optional<SkillTaxonomy> findSkillByAlias(String alias) {
        // Normalize: lowercase, trim, collapse whitespace
        String normalized = alias.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
        return skillTaxonomyRepository.findByCanonicalNameOrAliasesContaining(normalized);
    }

    @Override
    public SkillTaxonomy resolveSkillOrThrow(String alias) {
        return findSkillByAlias(alias)
            .orElseThrow(() -> new DomainException(ErrorCode.RESOURCE_NOT_FOUND,
                "Skill not found in taxonomy: " + alias));
        // NOTE: If a dedicated SKILL_NOT_FOUND error code is needed for client UX,
        // add it to ErrorCode enum as T001 (Taxonomy) and update this line.
    }

    @Override
    public List<TaxonomyDto.SkillItem> listSkills() {
        return skillTaxonomyRepository.findAll().stream()
            .map(TaxonomyDto.SkillItem::from)
            .toList();
    }
}
```

## 13. ResumeAnalysisWorker (DistributedLock + MDC)

```java
// domain/resume/worker/ResumeAnalysisWorker.java
@Component
@RequiredArgsConstructor
@Slf4j
public class ResumeAnalysisWorker {

    private final ResumeAnalysisService resumeAnalysisService;
    private final RedisQueueConsumer queueConsumer;

    @Scheduled(fixedDelay = 500)
    public void poll() {
        ResumeAnalysisMessage msg =
            queueConsumer.pop("queue:resume-analysis", ResumeAnalysisMessage.class);
        if (msg == null) return;

        MDC.put("traceId", msg.traceId());
        MDC.put("userId", String.valueOf(msg.userId()));
        try {
            // @DistributedLock is on ResumeAnalysisServiceImpl.analyze()
            // key: 'lock:resume-analysis:' + userId + ':' + resumeId
            // guarantees at-most-one concurrent analysis per resume
            resumeAnalysisService.analyze(msg.userId(), msg.resumeId());
        } catch (Exception e) {
            log.error("ResumeAnalysisWorker failed - userId={} resumeId={}",
                msg.userId(), msg.resumeId(), e);
        } finally {
            MDC.clear();   // must always restore MDC to avoid context bleed across threads
        }
    }
}
```

Key rules:
- MDC is set from the message before calling the service and cleared in `finally`.
- `@DistributedLock` lives on `ResumeAnalysisServiceImpl.analyze()`, not on the worker, so lock contention is handled transparently by `DistributedLockAspect`.
- Worker catches all exceptions to prevent the scheduler thread from dying.

## 14. JobNormalizationWorker (JobNormalizationValidator usage)

```java
// domain/job/worker/JobNormalizationWorker.java
@Component
@RequiredArgsConstructor
@Slf4j
public class JobNormalizationWorker {

    private final JobNormalizer jobNormalizer;
    private final JobRepository jobRepository;
    private final RawJobRepository rawJobRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final RedisQueueConsumer queueConsumer;

    @Scheduled(fixedDelay = 500)
    public void poll() {
        JobNormalizationMessage msg =
            queueConsumer.pop("queue:job-normalization", JobNormalizationMessage.class);
        if (msg == null) return;

        MDC.put("traceId", msg.traceId());
        try {
            RawJob rawJob = rawJobRepository.getByIdOrThrow(msg.rawJobId());

            // JobNormalizer.normalize() calls AiJobNormalizer then JobNormalizationValidator.validate()
            // Validation failure returns Job(status=NEEDS_REVIEW) — never throws to the worker
            Job job = jobNormalizer.normalize(rawJob);
            jobRepository.upsert(job);

            if (job.isActive()) {
                eventPublisher.publishEvent(new JobNormalizedEvent(job.getId(), rawJob.getId(), rawJob.getSource()));
            }
        } catch (Exception e) {
            log.error("JobNormalizationWorker failed - rawJobId={}", msg.rawJobId(), e);
        } finally {
            MDC.clear();
        }
    }
}
```

Key rules:
- `JobNormalizationValidator.validate()` is called inside `JobNormalizer.normalize()`, not the worker.
- If validation fails (low confidence or schema error), `normalize()` returns `Job.needsReview(...)` — the worker saves that state rather than retrying.
- `JobNormalizedEvent` is only published for `ACTIVE` jobs to avoid triggering spurious match recalculation.

## 15. AuthServiceImpl.signup

```java
// domain/auth/service/AuthServiceImpl.java
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public AuthDto.SignupResponse signup(AuthDto.SignupRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new DomainException(ErrorCode.INVALID_REQUEST, "이미 사용 중인 이메일입니다.");
        }

        String hashedPassword = passwordEncoder.encode(request.password()); // BCrypt strength=10

        User user = User.create(request.email(), hashedPassword, request.name());
        User saved = userRepository.save(user);

        eventPublisher.publishEvent(new UserCreatedEvent(saved.getId()));

        // No token issued at signup — user must call /login separately
        return AuthDto.SignupResponse.from(saved);
    }
}
```

Key rules:
- Duplicate email check throws `INVALID_REQUEST` before any hashing.
- `BCryptPasswordEncoder(10)` is the project-standard encoder declared in `SecurityConfig`.
- No access token or refresh token is issued; signup and login are separate flows.
- `UserCreatedEvent` is published after the user is persisted.

## 16. AuthServiceImpl.login

```java
@Override
public AuthDto.LoginResponse login(AuthDto.LoginRequest request, HttpServletResponse response) {
    User user = userRepository.findByEmail(request.email())
        .orElseThrow(() -> new DomainException(ErrorCode.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다."));

    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
        throw new DomainException(ErrorCode.UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    String accessToken  = tokenProvider.generateToken(user.getId());   // JWT, 1h
    String refreshToken = UUID.randomUUID().toString();                 // opaque UUID, 7d

    redisTokenRepository.saveAccessToken(user.getId(), accessToken);   // auth:access:{userId}, TTL 1h
    redisTokenRepository.saveRefreshToken(user.getId(), refreshToken); // auth:refresh:{userId}, TTL 7d

    ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken)
        .httpOnly(true).secure(true).sameSite("Strict")
        .maxAge(Duration.ofDays(7)).path("/").build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

    return AuthDto.LoginResponse.of(accessToken);
}
```

Key rules:
- Both email-not-found and wrong-password return the same `UNAUTHORIZED` message to prevent user enumeration.
- Access token stored in Redis whitelist (`auth:access:{userId}`) so re-login immediately invalidates prior session.
- Refresh token stored separately (`auth:refresh:{userId}`) with 7-day TTL.
- `refreshToken` cookie is `HttpOnly; Secure; SameSite=Strict`.
- Only `accessToken` is returned in the response body.

## 17. AuthServiceImpl.reissue

```java
@Override
public AuthDto.TokenResponse reissue(String refreshToken, HttpServletResponse response) {
    if (refreshToken == null || refreshToken.isBlank()) {
        throw new DomainException(ErrorCode.UNAUTHORIZED, "Refresh token이 없습니다.");
    }

    Long userId = parseUserIdFromRefreshToken(refreshToken); // look up by value in Redis
    if (!redisTokenRepository.isRefreshTokenValid(userId, refreshToken)) {
        throw new DomainException(ErrorCode.UNAUTHORIZED, "유효하지 않은 Refresh token입니다.");
    }

    // Rotate: delete old, issue new
    String newAccessToken  = tokenProvider.generateToken(userId);
    String newRefreshToken = UUID.randomUUID().toString();

    redisTokenRepository.saveAccessToken(userId, newAccessToken);    // replaces old entry, resets TTL
    redisTokenRepository.deleteRefreshToken(userId);
    redisTokenRepository.saveRefreshToken(userId, newRefreshToken);

    ResponseCookie cookie = ResponseCookie.from("refreshToken", newRefreshToken)
        .httpOnly(true).secure(true).sameSite("Strict")
        .maxAge(Duration.ofDays(7)).path("/").build();
    response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

    return AuthDto.TokenResponse.of(newAccessToken);
}
```

Key rules:
- Refresh token is read from the `HttpOnly` cookie by `AuthController` and passed into this method.
- Full rotation: old refresh token is deleted before storing the new one — prevents replay after use.
- New access token overwrites the Redis whitelist entry, which also resets the 1-hour TTL.
- If the refresh token is missing or not found in Redis, throws `UNAUTHORIZED`.

## 18. AuthServiceImpl.logout

```java
@Override
public void logout(Long userId, HttpServletResponse response) {
    redisTokenRepository.deleteAll(userId); // deletes auth:access:{userId} + auth:refresh:{userId}

    ResponseCookie expired = ResponseCookie.from("refreshToken", "")
        .httpOnly(true).secure(true).sameSite("Strict")
        .maxAge(Duration.ZERO).path("/").build();
    response.addHeader(HttpHeaders.SET_COOKIE, expired.toString());
}
```

Key rules:
- `redisTokenRepository.deleteAll(userId)` removes both `auth:access:{userId}` and `auth:refresh:{userId}` atomically.
- Cookie is cleared by setting `Max-Age=0` with the same attributes as when it was set.
- Logout requires a valid access token (`POST /api/v1/auth/logout` is an authenticated endpoint per spec 16 § 6).
- No event is published for logout; the Redis deletion is the authoritative state change.

## 19. UserServiceImpl.getMe

```java
// domain/user/service/UserServiceImpl.java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;

    @Override
    public UserDto.ProfileResponse getMe(Long userId) {
        User user = userRepository.getByIdOrThrow(userId); // throws RESOURCE_NOT_FOUND (E004) if missing
        return UserDto.ProfileResponse.from(user);
    }
}
```

Key rules:
- `userId` is resolved by `@CurrentUser` in the controller — `UserContext.getUserId()` is never called inside the service.
- `getByIdOrThrow` is the repository port convention (spec 08 §1); `UserRepository.getByIdOrThrow` throws `DomainException(RESOURCE_NOT_FOUND)` on miss.
- Read-only transaction: no state is mutated.

## 20. UserServiceImpl.updateMe

```java
@Override
@Transactional
public UserDto.UpdateResponse updateMe(Long userId, UserDto.UpdateRequest request) {
    User user = userRepository.getByIdOrThrow(userId);

    user.applyPatch(request.name(), request.profileImageUrl()); // entity enforces invariants
    User saved = userRepository.save(user);

    eventPublisher.publishEvent(new UserUpdatedEvent(saved.getId()));

    return UserDto.UpdateResponse.from(saved);
}
```

Key rules:
- `User.applyPatch(...)` is the single place where patch logic lives; the service never sets fields directly.
- Only non-null patch fields are applied — null values in `request` are treated as "no change" inside `applyPatch`.
- `UserUpdatedEvent` is published after the DB save, not before.
- Returns the updated DTO so the controller can respond with the new state.

## 21. UserServiceImpl.deleteMe

```java
@Override
@Transactional
public void deleteMe(Long userId) {
    User user = userRepository.getByIdOrThrow(userId);

    user.deactivate(); // sets status=DEACTIVATED, records deactivatedAt
    userRepository.save(user);

    redisTokenRepository.deleteAll(userId); // invalidate all active sessions immediately

    eventPublisher.publishEvent(new UserDeactivatedEvent(userId));
}
```

Key rules:
- Soft delete: `user.deactivate()` sets `UserStatus.DEACTIVATED` and stamps `deactivatedAt`; the row is not removed.
- Auth tokens are cleared from Redis synchronously so the deactivated user cannot make further API calls.
- `UserDeactivatedEvent` is published last — downstream listeners (candidate graph cleanup, etc.) react to this event.
- Permanent hard delete is out of scope for MVP.

## 22. CandidateServiceImpl.getGraph

```java
// domain/candidate/service/CandidateServiceImpl.java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class CandidateServiceImpl implements CandidateService {

    private final CandidateGraphRepository candidateGraphRepository;
    private final CandidatePreferenceRepository candidatePreferenceRepository;

    @Override
    public CandidateDto.GraphResponse getGraph(Long userId) {
        CandidateGraph graph = candidateGraphRepository.findActiveByUserId(userId)
            .orElseThrow(() -> new DomainException(ErrorCode.CANDIDATE_NOT_FOUND));

        return CandidateDto.GraphResponse.of(
            graph.id(),          // candidateGraphId
            graph.version(),
            graph.status(),
            graph.skillProfile().skills(),   // skills — embedded in CandidateGraph
            graph.projectProfile().projects(), // projects
            graph.preferences()  // embedded CandidatePreference snapshot
        );
    }
}
```

Key rules:

- Method is read-only; no `@Transactional` write annotation.
- Skills come from the embedded `SkillProfile` inside `CandidateGraph` — do not query a separate collection.
- Throws `CANDIDATE_NOT_FOUND` (C001) when no active graph exists for the user.
- Returns version and status so clients can display `stale` or `building` states.

## 23. CandidateServiceImpl.updatePreferences

```java
@Override
@Transactional
public CandidateDto.PreferenceResponse updatePreferences(Long userId,
                                                          CandidateDto.PreferenceRequest request) {
    CandidatePreference preference = candidatePreferenceRepository.findByUserId(userId)
        .orElse(CandidatePreference.defaultPreference());

    preference.update(
        request.countries(),
        request.employmentTypes(),
        request.remoteTypes(),
        request.roleCategories()
    );

    CandidatePreference saved = candidatePreferenceRepository.save(preference);

    // Rebuild graph so embedded preferences snapshot is fresh for MatchCalculator.
    // MatchCalculator uses graph.preferences() — without rebuild, match scores use stale data.
    CandidateGraph graph = candidateGraphBuilder.rebuild(userId);
    CandidateGraph savedGraph = candidateGraphRepository.save(graph);

    eventPublisher.publishEvent(new CandidateGraphUpdatedEvent(
        userId, savedGraph.id(), savedGraph.version(), "PREFERENCE_UPDATED"
    ));

    return CandidateDto.PreferenceResponse.from(saved);
}

// Event listener — lives in CandidateEventListener, NOT inside @Transactional
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
public void onCandidateGraphUpdated(CandidateGraphUpdatedEvent event) {
    redisMatchCacheRepository.invalidate(event.userId());
    // key evicted: match:user:{userId}:top
}
```

Key rules:

- `CandidatePreference.defaultPreference()` is used as a starting point when no preference document exists yet (first save).
- Graph must be rebuilt after preferences are saved so `graph.preferences()` used by `MatchCalculator` is current. This requires `candidateGraphBuilder` and `candidateGraphRepository` as dependencies of `CandidateServiceImpl`.
- `CandidateGraphUpdatedEvent` carries the real `savedGraph.id()` (not null) and is published inside `@Transactional` — Spring holds it until commit.
- `RedisMatchCacheRepository.invalidate()` is called **only** in `@TransactionalEventListener(AFTER_COMMIT)`, never inside `@Transactional`. This is the hard rule from `wiki/backend/matching.md`.
- Cache invalidation triggers match recalculation workers via `MatchEventListener` in a separate transaction.

## 24. MatchServiceImpl.getMatches

```java
// domain/matching/service/MatchServiceImpl.java
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class MatchServiceImpl implements MatchService {

    private final MatchRepository matchRepository;
    private final RedisMatchCacheRepository redisMatchCacheRepository;
    private final CandidateGraphRepository candidateGraphRepository;

    @Override
    public CursorResponse<MatchDto.ListItem> getMatches(Long userId, CursorRequest cursorRequest) {
        // 1. Check Redis cache (key: match:user:{userId}:top, TTL: 30m)
        //    Cache only applies to the first page (no cursor); subsequent pages go to MongoDB.
        if (cursorRequest.isFirstPage()) {
            Optional<List<MatchDto.ListItem>> cached = redisMatchCacheRepository.findTop(userId);
            if (cached.isPresent()) {
                return CursorResponse.of(cached.get(), null);
            }
        }

        // 2. Cache miss — query MongoDB with cursor pagination
        //    cursor encodes the last match's (score DESC, matchId ASC) position
        List<Match> matches = matchRepository.findByUserIdWithCursor(
            userId,
            cursorRequest.cursor(),
            cursorRequest.size() + 1   // fetch one extra to determine hasNext
        );

        boolean hasNext = matches.size() > cursorRequest.size();
        List<Match> page = hasNext ? matches.subList(0, cursorRequest.size()) : matches;
        String nextCursor = hasNext ? page.get(page.size() - 1).cursorToken() : null;

        // 3. Populate Redis cache on first-page miss
        if (cursorRequest.isFirstPage()) {
            redisMatchCacheRepository.putTop(userId,
                page.stream().map(MatchDto.ListItem::from).toList());
        }

        return CursorResponse.of(
            page.stream().map(MatchDto.ListItem::from).toList(),
            nextCursor
        );
    }
}
```

Key rules:

- Redis key is `match:user:{userId}:top`; TTL is 30 minutes (set by `RedisMatchCacheRepository.putTop`).
- Cache lookup and population apply to the **first page only** (no cursor token present).
- MongoDB query uses cursor pagination ordered by `(score DESC, matchId ASC)` for stable paging.
- Fetch `size + 1` rows to detect `hasNext` without a separate `count()` query.

## 25. MatchServiceImpl.getMatchDetail

```java
@Override
public MatchDto.DetailResponse getMatchDetail(Long userId, String matchId) {
    Match match = matchRepository.getByIdOrThrow(matchId);  // throws MATCH_NOT_FOUND

    // Ownership check — a user may not view another user's match detail
    if (!match.userId().equals(userId)) {
        throw new DomainException(ErrorCode.FORBIDDEN);
    }

    ScoreBreakdown breakdown = match.scoreBreakdown();

    return MatchDto.DetailResponse.of(
        match.id(),
        match.jobId(),
        match.score(),
        match.status(),
        MatchDto.ScoreBreakdownDto.of(
            breakdown.skillScore(),      // 45% weight — skill match component
            breakdown.evidenceScore(),   // 25% weight — GitHub / resume evidence component
            breakdown.roleScore(),       // 15% weight — role category alignment
            breakdown.preferenceScore(), // 10% weight — country, remote, employment type
            breakdown.freshnessScore()   //  5% weight — recency decay
        ),
        match.matchedSkills(),
        match.missingSkills(),
        match.explanation(),
        match.stale()
    );
}
```

Key rules:

- All five `ScoreBreakdown` components (skill, evidence, role, preference, freshness) must be present in the response — do not omit any component even if its value is 0.
- Ownership is validated before returning data; mismatch throws `FORBIDDEN` (E003).
- `match.stale()` surfaces whether the score is from a superseded graph version, letting clients show a "recalculating" badge.
- No Redis cache for detail — detail is a single-document lookup by `matchId` and is not in the hot path.
