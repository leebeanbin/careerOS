package com.careeros.domain.audit.event;

import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.event.ResumeUploadedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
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

    @EventListener
    @Async("eventExecutor")
    public void onResumeAnalysisFailed(ResumeAnalysisFailedEvent event) {
        auditService.recordActivity(event.userId(), "RESUME_ANALYSIS_FAILED", "RESUME", event.resumeId());
    }
}
