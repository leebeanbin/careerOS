package com.careeros.domain.advisor.scheduler;

import com.careeros.domain.advisor.service.AdvisorService;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WeeklyReportSchedulerTest {

    @Mock AdvisorService advisorService;
    @Mock CandidateGraphRepository candidateGraphRepository;
    @InjectMocks WeeklyReportScheduler scheduler;

    @Test
    void runWeeklyReports_triggersReportForEachEligibleUser() {
        when(candidateGraphRepository.findAllReadyUserIds()).thenReturn(List.of(1L, 2L, 3L));

        scheduler.runWeeklyReports();

        verify(advisorService).triggerReport(eq(1L), eq("WEEKLY"));
        verify(advisorService).triggerReport(eq(2L), eq("WEEKLY"));
        verify(advisorService).triggerReport(eq(3L), eq("WEEKLY"));
    }

    @Test
    void runWeeklyReports_noEligibleUsers_doesNothing() {
        when(candidateGraphRepository.findAllReadyUserIds()).thenReturn(List.of());

        scheduler.runWeeklyReports();

        verify(advisorService, never()).triggerReport(any(), any());
    }

    @Test
    void runWeeklyReports_singleUserFails_continuesForOthers() {
        when(candidateGraphRepository.findAllReadyUserIds()).thenReturn(List.of(10L, 20L));
        doThrow(new RuntimeException("queue error")).when(advisorService).triggerReport(eq(10L), any());

        // must not throw
        scheduler.runWeeklyReports();

        verify(advisorService).triggerReport(eq(20L), eq("WEEKLY"));
    }
}
