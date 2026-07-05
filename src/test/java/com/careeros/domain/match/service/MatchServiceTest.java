package com.careeros.domain.match.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.candidate.repository.CandidatePreferenceRepository;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.dto.MatchDto;
import com.careeros.domain.match.entity.Match;
import com.careeros.domain.match.entity.MatchExplanation;
import com.careeros.domain.match.entity.ScoreBreakdown;
import com.careeros.domain.match.event.MatchCalculatedEvent;
import com.careeros.domain.match.event.StrongMatchFoundEvent;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.domain.match.repository.RedisMatchCacheRepository;
import com.careeros.global.exception.DomainException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceTest {

    @Mock MatchRepository matchRepository;
    @Mock RedisMatchCacheRepository matchCacheRepository;
    @Mock CandidateGraphRepository candidateGraphRepository;
    @Mock CandidatePreferenceRepository candidatePreferenceRepository;
    @Mock JobRepository jobRepository;
    @Mock MatchCalculator matchCalculator;
    @Mock MatchExplanationBuilder explanationBuilder;
    @Mock ApplicationEventPublisher eventPublisher;
    @Spy SimpleMeterRegistry meterRegistry;
    @InjectMocks MatchServiceImpl matchService;

    @Test
    void calculateMatch_noGraph_skips() {
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.empty());

        matchService.calculateMatch(1L, "job-1");

        verify(matchRepository, never()).save(any());
    }

    @Test
    void calculateMatch_jobNotFound_skips() {
        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(CandidateGraph.empty(1L)));
        when(jobRepository.findById("job-1")).thenReturn(Optional.empty());

        matchService.calculateMatch(1L, "job-1");

        verify(matchRepository, never()).save(any());
    }

    @Test
    void calculateMatch_jobExpired_skips() {
        Job job = activeJob();
        job.expire();

        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(CandidateGraph.empty(1L)));
        when(jobRepository.findById("job-1")).thenReturn(Optional.of(job));

        matchService.calculateMatch(1L, "job-1");

        verify(matchRepository, never()).save(any());
    }

    @Test
    void calculateMatch_success_savesAndPublishesEvents() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        Job job = activeJob();
        ScoreBreakdown breakdown = ScoreBreakdown.of(60, 50, 40, 30, 20);
        MatchExplanation explanation = MatchExplanation.deterministic("ok", List.of("Java"), List.of(), List.of());

        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(jobRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(candidatePreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(matchRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.empty());
        when(matchCalculator.calculate(any(), any(), any())).thenReturn(breakdown);
        when(explanationBuilder.build(any(), any(), any(), any())).thenReturn(explanation);
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        matchService.calculateMatch(1L, "job-1");

        verify(matchRepository).save(any(Match.class));
        verify(eventPublisher).publishEvent(any(MatchCalculatedEvent.class));
    }

    @Test
    void calculateMatch_strongMatch_publishesStrongMatchEvent() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        Job job = activeJob();
        ScoreBreakdown breakdown = ScoreBreakdown.of(100, 100, 100, 100, 100); // total > 70
        MatchExplanation explanation = MatchExplanation.deterministic("great", List.of("Java"), List.of(), List.of());

        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(jobRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(candidatePreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(matchRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.empty());
        when(matchCalculator.calculate(any(), any(), any())).thenReturn(breakdown);
        when(explanationBuilder.build(any(), any(), any(), any())).thenReturn(explanation);
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        matchService.calculateMatch(1L, "job-1");

        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, times(2)).publishEvent(captor.capture());
        assertThat(captor.getAllValues()).anyMatch(e -> e instanceof StrongMatchFoundEvent);
    }

    @Test
    void calculateMatch_unknownRoleCategory_hidesTheMatch() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        Job job = Job.create("raw-1", JobSource.GREENHOUSE, "src-1",
                "http://src", "http://apply", "Designer", "Acme", "desc",
                RoleCategory.UNKNOWN, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(), List.of());
        // neutral defaults across several dimensions can still add up to a plausible-looking score
        ScoreBreakdown breakdown = ScoreBreakdown.of(50, 50, 50, 100, 100);
        MatchExplanation explanation = MatchExplanation.deterministic("n/a", List.of(), List.of(), List.of());

        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(jobRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(candidatePreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(matchRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.empty());
        when(matchCalculator.calculate(any(), any(), any())).thenReturn(breakdown);
        when(explanationBuilder.build(any(), any(), any(), any())).thenReturn(explanation);
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        matchService.calculateMatch(1L, "job-1");

        ArgumentCaptor<Match> saved = ArgumentCaptor.forClass(Match.class);
        verify(matchRepository).save(saved.capture());
        assertThat(saved.getValue().isHidden()).isTrue();
    }

    @Test
    void calculateMatch_calculatorThrows_marksFailedAndSaves() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        Job job = activeJob();

        when(candidateGraphRepository.findByUserId(1L)).thenReturn(Optional.of(graph));
        when(jobRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(candidatePreferenceRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(matchRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.empty());
        when(matchCalculator.calculate(any(), any(), any())).thenThrow(new RuntimeException("AI down"));
        when(matchRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        matchService.calculateMatch(1L, "job-1");

        ArgumentCaptor<Match> saved = ArgumentCaptor.forClass(Match.class);
        verify(matchRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus().name()).isEqualTo("FAILED");
    }

    @Test
    void listMatches_cacheHit_skipsMongoDB() {
        List<MatchDto.ListItem> cached = List.of();
        when(matchCacheRepository.findTop(1L)).thenReturn(Optional.of(cached));

        List<MatchDto.ListItem> result = matchService.listMatches(1L);

        assertThat(result).isSameAs(cached);
        verify(matchRepository, never()).findVisibleByUserId(any());
    }

    @Test
    void listMatches_cacheMiss_loadsFromDBAndCaches() {
        when(matchCacheRepository.findTop(1L)).thenReturn(Optional.empty());
        when(matchRepository.findVisibleByUserId(1L)).thenReturn(List.of());

        List<MatchDto.ListItem> result = matchService.listMatches(1L);

        assertThat(result).isEmpty();
        verify(matchCacheRepository).putTop(eq(1L), any());
    }

    @Test
    void getMatch_ownershipMismatch_throws403() {
        Match match = Match.pending(2L, "job-1"); // owned by userId=2

        when(matchRepository.getByIdOrThrow("m1")).thenReturn(match);

        assertThatThrownBy(() -> matchService.getMatch("m1", 1L))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void hideMatch_ownershipMismatch_throws403() {
        Match match = Match.pending(2L, "job-1");

        when(matchRepository.getByIdOrThrow("m1")).thenReturn(match);

        assertThatThrownBy(() -> matchService.hideMatch("m1", 1L))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void hideMatch_success_invalidatesCache() {
        Match match = Match.pending(1L, "job-1");
        when(matchRepository.getByIdOrThrow("m1")).thenReturn(match);
        when(matchRepository.save(any())).thenReturn(match);

        matchService.hideMatch("m1", 1L);

        verify(matchCacheRepository).invalidate(1L);
    }

    private Job activeJob() {
        return Job.create("raw-1", JobSource.GREENHOUSE, "src-1",
                "http://src", "http://apply", "Engineer", "Acme", "desc",
                RoleCategory.BACKEND_ENGINEER, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(), List.of());
    }
}
