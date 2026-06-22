package com.careeros.domain.notification.event;

import com.careeros.domain.advisor.entity.ReportType;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.match.event.StrongMatchFoundEvent;
import com.careeros.domain.notification.entity.NotificationType;
import com.careeros.domain.notification.service.NotificationService;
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

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAdvisorReportGenerated(AdvisorReportGeneratedEvent event) {
        try {
            Map<String, String> metadata = new HashMap<>();
            metadata.put("reportId", event.reportId());
            metadata.put("reportType", event.reportType().name());
            if (event.reportType() == ReportType.RULE_BASED) {
                metadata.put("simplified", "true");
            }

            notificationService.createNotification(
                    event.userId(),
                    NotificationType.ADVISOR_REPORT_READY,
                    event.reportType() == ReportType.RULE_BASED
                            ? "커리어 요약 리포트가 준비되었습니다 (간소화 보기)."
                            : "AI 커리어 분석 리포트가 준비되었습니다.",
                    metadata
            );
        } catch (Exception e) {
            log.error("Failed to create ADVISOR_REPORT_READY notification for userId={}", event.userId(), e);
        }
    }
}
