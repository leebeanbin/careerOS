package com.careeros.domain.advisor.service;

import com.careeros.domain.advisor.dto.AdvisorDto;
import com.careeros.domain.advisor.entity.AdvisorReport;
import com.careeros.domain.advisor.entity.ReportStatus;
import com.careeros.domain.advisor.event.AdvisorReportGeneratedEvent;
import com.careeros.domain.advisor.repository.AdvisorReportRepository;
import com.careeros.domain.advisor.repository.RedisAdvisorCacheRepository;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.common.RedisQueueConsumer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdvisorServiceTest {

    @Mock AdvisorReportRepository reportRepository;
    @Mock RedisAdvisorCacheRepository advisorCacheRepository;
    @Mock CandidateGraphRepository graphRepository;
    @Mock AdvisorReportGenerator reportGenerator;
    @Mock RuleBasedAdvisorFallback fallback;
    @Mock ApplicationEventPublisher eventPublisher;
    @Mock RedisQueueConsumer redisQueueConsumer;
    @Mock ObjectMapper objectMapper;
    @Mock ResumeRepository resumeRepository;
    @InjectMocks AdvisorServiceImpl advisorService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(advisorService, "advisorQueueKey", "queue:advisor-report");
    }

    @Test
    void getDashboard_noReport_returnsNull() {
        when(advisorCacheRepository.find(1L)).thenReturn(Optional.empty());
        when(reportRepository.findLatestByUserId(1L)).thenReturn(Optional.empty());

        AdvisorDto.DashboardResponse result = advisorService.getDashboard(1L);

        assertThat(result).isNull();
        verify(advisorCacheRepository, never()).put(any(), any());
    }

    @Test
    void getDashboard_cacheHit_skipsMongoDB() {
        AdvisorDto.DashboardResponse cached = mock(AdvisorDto.DashboardResponse.class);
        when(advisorCacheRepository.find(1L)).thenReturn(Optional.of(cached));

        AdvisorDto.DashboardResponse result = advisorService.getDashboard(1L);

        assertThat(result).isSameAs(cached);
        verify(reportRepository, never()).findLatestByUserId(any());
    }

    @Test
    void generateReport_noGraph_failsReport() {
        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        when(reportRepository.getByIdOrThrow("rep-1")).thenReturn(report);
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(reportRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        advisorService.generateReport("rep-1", 1L, "MANUAL");

        assertThat(report.getStatus()).isEqualTo(ReportStatus.FAILED);
        verify(fallback, never()).populate(any(), any(), any());
    }

    @Test
    void generateReport_withGraph_callsFallbackAndPublishesEvent() {
        AdvisorReport report = AdvisorReport.generating(1L, "MANUAL");
        CandidateGraph graph = mock(CandidateGraph.class);
        when(reportRepository.getByIdOrThrow("rep-2")).thenReturn(report);
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(reportRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(resumeRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(reportGenerator.tryGenerate(any(), any(), any(), any())).thenReturn(false);
        doNothing().when(fallback).populate(any(), any(), any());

        advisorService.generateReport("rep-2", 1L, "MANUAL");

        verify(fallback).populate(report, graph, 1L);
        verify(eventPublisher).publishEvent(isA(AdvisorReportGeneratedEvent.class));
    }
}
