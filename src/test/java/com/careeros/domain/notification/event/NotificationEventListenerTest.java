package com.careeros.domain.notification.event;

import com.careeros.domain.advisor.entity.ReportType;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.github.event.GithubSyncFailedEvent;
import com.careeros.domain.match.event.StrongMatchFoundEvent;
import com.careeros.domain.notification.entity.NotificationType;
import com.careeros.domain.notification.service.NotificationService;
import com.careeros.domain.resume.event.ResumeAnalysisFailedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock NotificationService notificationService;
    @InjectMocks NotificationEventListener listener;

    @Test
    void onStrongMatchFound_createsNotification() {
        listener.onStrongMatchFound(new StrongMatchFoundEvent(1L, "match-1", 87.5));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.STRONG_MATCH_FOUND), anyString(), anyMap());
    }

    @Test
    void onAdvisorReportGenerated_ai_createsAdvisorReadyNotification() {
        listener.onAdvisorReportGenerated(
                new AdvisorReportGeneratedEvent(1L, "rep-1", ReportType.AI, "MANUAL", 0));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.ADVISOR_REPORT_READY), anyString(), anyMap());
        verify(notificationService, never()).createNotification(
                anyLong(), eq(NotificationType.NEW_APPLY_NOW_RECOMMENDATION), anyString(), anyMap());
    }

    @Test
    void onAdvisorReportGenerated_withApplyNow_createsApplyNowNotification() {
        listener.onAdvisorReportGenerated(
                new AdvisorReportGeneratedEvent(1L, "rep-2", ReportType.AI, "MANUAL", 3));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.ADVISOR_REPORT_READY), anyString(), anyMap());
        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.NEW_APPLY_NOW_RECOMMENDATION), anyString(), anyMap());
    }

    @Test
    void onAdvisorReportGenerated_ruleBased_includesSimplifiedFlag() {
        listener.onAdvisorReportGenerated(
                new AdvisorReportGeneratedEvent(1L, "rep-3", ReportType.RULE_BASED, "MANUAL", 0));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.ADVISOR_REPORT_READY),
                argThat(msg -> msg.contains("간소화")),
                argThat(meta -> "true".equals(meta.get("simplified"))));
    }

    @Test
    void onResumeAnalysisFailed_createsNotification() {
        listener.onResumeAnalysisFailed(new ResumeAnalysisFailedEvent(1L, "resume-1", "OCR_FAILED"));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.RESUME_ANALYSIS_FAILED), anyString(),
                argThat(meta -> "resume-1".equals(meta.get("resumeId"))));
    }

    @Test
    void onGithubSyncFailed_createsNotification() {
        listener.onGithubSyncFailed(new GithubSyncFailedEvent("sync-1", 1L, "RATE_LIMITED"));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.GITHUB_SYNC_FAILED), anyString(),
                argThat(meta -> "sync-1".equals(meta.get("syncId"))));
    }

    @Test
    void onAdvisorReportGenerated_weeklyTrigger_createsWeeklyReportReadyNotification() {
        listener.onAdvisorReportGenerated(
                new AdvisorReportGeneratedEvent(1L, "rep-4", ReportType.AI, "WEEKLY", 0));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.WEEKLY_REPORT_READY),
                argThat(msg -> msg.contains("이번 주")),
                anyMap());
        verify(notificationService, never()).createNotification(
                anyLong(), eq(NotificationType.ADVISOR_REPORT_READY), anyString(), anyMap());
    }

    @Test
    void onAdvisorReportGenerated_weeklyTriggerCaseInsensitive_createsWeeklyNotification() {
        listener.onAdvisorReportGenerated(
                new AdvisorReportGeneratedEvent(1L, "rep-5", ReportType.AI, "weekly", 0));

        verify(notificationService).createNotification(
                eq(1L), eq(NotificationType.WEEKLY_REPORT_READY), anyString(), anyMap());
    }

    @Test
    void onStrongMatchFound_serviceThrows_doesNotPropagate() {
        doThrow(new RuntimeException("db error")).when(notificationService)
                .createNotification(anyLong(), any(), anyString(), anyMap());

        // must not throw
        listener.onStrongMatchFound(new StrongMatchFoundEvent(1L, "match-x", 90.0));
    }
}
