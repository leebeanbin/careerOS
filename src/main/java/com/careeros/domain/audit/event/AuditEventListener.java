package com.careeros.domain.audit.event;

import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.github.event.GithubSyncedEvent;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.match.event.MatchCalculatedEvent;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.event.ResumeUploadedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class AuditEventListener {

    private final AuditService auditService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onResumeUploaded(ResumeUploadedEvent event) {
        auditService.recordActivity(event.userId(), "RESUME_UPLOADED", "RESUME", event.resumeId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onResumeAnalyzed(ResumeAnalyzedEvent event) {
        auditService.recordActivity(event.userId(), "RESUME_ANALYZED", "RESUME", event.resumeId());
    }

    // analyze() catches failures, saves FAILED state, and COMMITS — the tx never
    // rolls back, so AFTER_ROLLBACK meant this audit record was never written
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onResumeAnalysisFailed(ResumeAnalysisFailedEvent event) {
        auditService.recordActivity(event.userId(), "RESUME_ANALYSIS_FAILED", "RESUME", event.resumeId());
    }

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onGithubSynced(GithubSyncedEvent event) {
        auditService.recordActivity(event.userId(), "GITHUB_SYNCED", "GITHUB_SYNC", event.syncId());
    }

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onJobNormalized(JobNormalizedEvent event) {
        auditService.recordActivity(null, "JOB_NORMALIZED", "JOB", event.jobId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onMatchCalculated(MatchCalculatedEvent event) {
        auditService.recordActivity(event.userId(), "MATCH_CALCULATED", "MATCH", event.matchId());
    }
}
