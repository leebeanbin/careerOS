package com.careeros.domain.audit.service;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.repository.ActivityLogRepository;
import com.careeros.domain.audit.repository.AiCallHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock AiCallHistoryRepository aiCallHistoryRepository;
    @Mock ActivityLogRepository activityLogRepository;
    @InjectMocks AuditServiceImpl service;

    @Test
    void recordAiCall_savesHistory() {
        AiCallHistory history = AiCallHistory.success("ADVISOR_REPORT", "gpt-4o", 1200, 850);
        when(aiCallHistoryRepository.save(history)).thenReturn(history);

        service.recordAiCall(history);

        verify(aiCallHistoryRepository).save(history);
    }

    @Test
    void recordAiCall_repositoryThrows_swallowsException() {
        AiCallHistory history = AiCallHistory.success("RESUME_ANALYSIS", "gpt-4o-mini", 500, 400);
        doThrow(new RuntimeException("MongoDB down")).when(aiCallHistoryRepository).save(any());

        assertThatNoException().isThrownBy(() -> service.recordAiCall(history));
    }

    @Test
    void recordActivity_savesLog() {
        when(activityLogRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.recordActivity(1L, "RESUME_UPLOADED", "RESUME", "resume-123");

        verify(activityLogRepository).save(any());
    }

    @Test
    void recordActivity_repositoryThrows_swallowsException() {
        doThrow(new RuntimeException("MongoDB down")).when(activityLogRepository).save(any());

        assertThatNoException().isThrownBy(() ->
                service.recordActivity(1L, "RESUME_UPLOADED", "RESUME", "resume-123"));
    }
}
