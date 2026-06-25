package com.careeros.domain.audit.event;

import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.github.event.GithubSyncedEvent;
import com.careeros.domain.job.event.JobNormalizedEvent;
import com.careeros.domain.match.event.MatchCalculatedEvent;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.event.ResumeUploadedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditEventListenerTest {

    @Mock AuditService auditService;
    @InjectMocks AuditEventListener listener;

    @Test
    void onResumeUploaded_recordsActivity() {
        listener.onResumeUploaded(new ResumeUploadedEvent(1L, "r-1", "trace-1"));

        verify(auditService).recordActivity(1L, "RESUME_UPLOADED", "RESUME", "r-1");
    }

    @Test
    void onResumeAnalyzed_recordsActivity() {
        listener.onResumeAnalyzed(new ResumeAnalyzedEvent(1L, "r-1"));

        verify(auditService).recordActivity(1L, "RESUME_ANALYZED", "RESUME", "r-1");
    }

    @Test
    void onResumeAnalysisFailed_recordsActivity() {
        listener.onResumeAnalysisFailed(new ResumeAnalysisFailedEvent(1L, "r-1", "timeout"));

        verify(auditService).recordActivity(1L, "RESUME_ANALYSIS_FAILED", "RESUME", "r-1");
    }

    @Test
    void onGithubSynced_recordsActivity() {
        listener.onGithubSynced(new GithubSyncedEvent("sync-1", 1L, 3));

        verify(auditService).recordActivity(1L, "GITHUB_SYNCED", "GITHUB_SYNC", "sync-1");
    }

    @Test
    void onJobNormalized_recordsActivityWithNullUserId() {
        listener.onJobNormalized(new JobNormalizedEvent("job-1", "raw-1", "GREENHOUSE"));

        verify(auditService).recordActivity(null, "JOB_NORMALIZED", "JOB", "job-1");
    }

    @Test
    void onMatchCalculated_recordsActivity() {
        listener.onMatchCalculated(new MatchCalculatedEvent("m-1", 1L, 85.0, 70.0));

        verify(auditService).recordActivity(1L, "MATCH_CALCULATED", "MATCH", "m-1");
    }
}
