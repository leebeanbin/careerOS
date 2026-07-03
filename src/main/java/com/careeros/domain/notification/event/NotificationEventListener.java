package com.careeros.domain.notification.event;

import com.careeros.domain.advisor.entity.ReportType;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.github.event.GithubSyncFailedEvent;
import com.careeros.domain.match.event.StrongMatchFoundEvent;
import com.careeros.domain.notification.entity.NotificationType;
import com.careeros.domain.notification.service.NotificationService;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private final NotificationService notificationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStrongMatchFound(StrongMatchFoundEvent event) {
        try {
            Map<String, String> metadata = new HashMap<>();
            metadata.put("matchId", event.matchId());
            metadata.put("score", String.valueOf(event.score()));
            notificationService.createNotification(
                    event.userId(),
                    NotificationType.STRONG_MATCH_FOUND,
                    String.format("높은 적합도(%.0f점)의 채용 공고가 발견되었습니다!", event.score()),
                    metadata
            );
        } catch (Exception e) {
            log.error("Failed to create STRONG_MATCH_FOUND notification for userId={}", event.userId(), e);
        }
    }

    // fallbackExecution: published from the worker path (no active tx) —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onAdvisorReportGenerated(AdvisorReportGeneratedEvent event) {
        boolean isWeekly = "WEEKLY".equalsIgnoreCase(event.triggerReason());
        try {
            Map<String, String> metadata = new HashMap<>();
            metadata.put("reportId", event.reportId());
            metadata.put("reportType", event.reportType().name());
            if (event.reportType() == ReportType.RULE_BASED) {
                metadata.put("simplified", "true");
            }

            NotificationType type = isWeekly
                    ? NotificationType.WEEKLY_REPORT_READY
                    : NotificationType.ADVISOR_REPORT_READY;

            String message = isWeekly
                    ? "이번 주 커리어 리포트가 준비되었습니다."
                    : event.reportType() == ReportType.RULE_BASED
                            ? "커리어 요약 리포트가 준비되었습니다 (간소화 보기)."
                            : "AI 커리어 분석 리포트가 준비되었습니다.";

            notificationService.createNotification(event.userId(), type, message, metadata);
        } catch (Exception e) {
            log.error("Failed to create advisor report notification for userId={}", event.userId(), e);
        }

        if (event.applyNowCount() > 0) {
            try {
                Map<String, String> applyMeta = new HashMap<>();
                applyMeta.put("reportId", event.reportId());
                applyMeta.put("count", String.valueOf(event.applyNowCount()));
                notificationService.createNotification(
                        event.userId(),
                        NotificationType.NEW_APPLY_NOW_RECOMMENDATION,
                        String.format("지금 바로 지원할 수 있는 공고 %d개가 있습니다!", event.applyNowCount()),
                        applyMeta
                );
            } catch (Exception e) {
                log.error("Failed to create NEW_APPLY_NOW_RECOMMENDATION notification for userId={}", event.userId(), e);
            }
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onResumeAnalysisFailed(ResumeAnalysisFailedEvent event) {
        try {
            Map<String, String> metadata = new HashMap<>();
            metadata.put("resumeId", event.resumeId());
            metadata.put("reason", event.reason() != null ? event.reason() : "UNKNOWN");
            notificationService.createNotification(
                    event.userId(),
                    NotificationType.RESUME_ANALYSIS_FAILED,
                    "이력서 분석에 실패했습니다. 다시 업로드해 주세요.",
                    metadata
            );
        } catch (Exception e) {
            log.error("Failed to create RESUME_ANALYSIS_FAILED notification for userId={}", event.userId(), e);
        }
    }

    // fallbackExecution: the publisher is a Mongo-only service with no active tx —
    // without it this AFTER_COMMIT listener is silently skipped (event lost)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onGithubSyncFailed(GithubSyncFailedEvent event) {
        try {
            Map<String, String> metadata = new HashMap<>();
            metadata.put("syncId", event.syncId());
            metadata.put("reason", event.reason() != null ? event.reason() : "UNKNOWN");
            notificationService.createNotification(
                    event.userId(),
                    NotificationType.GITHUB_SYNC_FAILED,
                    "GitHub 저장소 동기화에 실패했습니다.",
                    metadata
            );
        } catch (Exception e) {
            log.error("Failed to create GITHUB_SYNC_FAILED notification for userId={}", event.userId(), e);
        }
    }
}
