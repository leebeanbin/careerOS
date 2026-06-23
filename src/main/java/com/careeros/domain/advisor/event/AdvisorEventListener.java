package com.careeros.domain.advisor.event;

import com.careeros.domain.advisor.repository.RedisAdvisorCacheRepository;
import com.careeros.domain.advisor.service.AdvisorService;
import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class AdvisorEventListener {

    private final AdvisorService advisorService;
    private final RedisAdvisorCacheRepository advisorCacheRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onCandidateGraphUpdated(CandidateGraphUpdatedEvent event) {
        log.debug("Triggering advisor report rebuild for userId={}", event.userId());
        advisorService.triggerReport(event.userId(), "GRAPH_UPDATED");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async("eventExecutor")
    public void onAdvisorReportGenerated(AdvisorReportGeneratedEvent event) {
        advisorCacheRepository.invalidate(event.userId());
        log.debug("Advisor cache invalidated after report generation: userId={} reportId={}",
                event.userId(), event.reportId());
    }
}
