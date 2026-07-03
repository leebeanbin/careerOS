package com.careeros.domain.candidate.event;

import com.careeros.domain.candidate.service.CandidateGraphBuilder;
import com.careeros.domain.github.event.GithubSyncedEvent;
import com.careeros.domain.resume.event.ResumeActivatedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class CandidateEventListener {

    private final CandidateGraphBuilder candidateGraphBuilder;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onResumeAnalyzed(ResumeAnalyzedEvent event) {
        log.debug("CandidateEventListener: resume analyzed userId={} resumeId={}",
                event.userId(), event.resumeId());
        candidateGraphBuilder.rebuild(event.userId(), event.resumeId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onResumeActivated(ResumeActivatedEvent event) {
        log.debug("CandidateEventListener: resume activated userId={} resumeId={}",
                event.userId(), event.resumeId());
        candidateGraphBuilder.rebuild(event.userId(), event.resumeId());
    }

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Async("eventExecutor")
    public void onGithubSynced(GithubSyncedEvent event) {
        log.debug("CandidateEventListener: github synced userId={} analyzed={}", event.userId(), event.analyzedCount());
        candidateGraphBuilder.rebuild(event.userId(), null);
    }
}
