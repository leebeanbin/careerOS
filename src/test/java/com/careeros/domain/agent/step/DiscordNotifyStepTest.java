package com.careeros.domain.agent.step;

import com.careeros.domain.agent.dto.ScoredJob;
import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.job.entity.*;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import com.careeros.global.outbound.NotificationChannelRouter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DiscordNotifyStepTest {

    @Mock NotificationChannelRouter notificationChannelRouter;
    @InjectMocks DiscordNotifyStep step;

    @Test
    void execute_strongMatch_sendsMatchAlert() {
        AgentContext ctx = ctxWithScore(1L, "job-1", 75.0);

        step.execute(ctx);

        verify(notificationChannelRouter).sendMatchAlert(argThat(alert ->
                alert.userId().equals(1L) && alert.jobId().equals("job-1") && alert.score() == 75.0));
    }

    @Test
    void execute_belowThreshold_skipsAlert() {
        AgentContext ctx = ctxWithScore(1L, "job-1", 69.9);

        step.execute(ctx);

        verify(notificationChannelRouter, never()).sendMatchAlert(any());
    }

    @Test
    void execute_emptyScoredJobs_skipsAlert() {
        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("scoredJobs", List.of());

        step.execute(ctx);

        verify(notificationChannelRouter, never()).sendMatchAlert(any());
    }

    @Test
    void execute_noGraphInContext_sendsAlertWithEmptySkills() {
        Job job = makeJob("job-1", List.of(JobSkill.required("Java")));
        setId(job, "job-1");
        ScoredJob scored = new ScoredJob(job, 80.0);

        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("scoredJobs", List.of(scored));

        step.execute(ctx);

        verify(notificationChannelRouter).sendMatchAlert(argThat(alert ->
                alert.matchedSkills().isEmpty() && alert.missingSkills().contains("Java")));
    }

    @Test
    void execute_withGraphAndNarrative_includesNarrativeInAlert() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(CandidateSkill.of("Java", 0.9, EvidenceStrength.STRONG, null)),
                List.of(), List.of(), "Backend");

        Job job = makeJob("job-1", List.of(JobSkill.required("Java")));
        setId(job, "job-1");
        ScoredJob scored = new ScoredJob(job, 82.0);

        AgentContext ctx = AgentContext.of(AgentIntent.RESUME_MATCHING, 1L)
                .with("scoredJobs", List.of(scored))
                .with("candidateGraph", graph)
                .with("narrative", "Great match for backend role.");

        var captor = ArgumentCaptor.forClass(com.careeros.global.outbound.dto.MatchAlertPayload.class);
        step.execute(ctx);

        verify(notificationChannelRouter).sendMatchAlert(captor.capture());
        assertThat(captor.getValue().narrative()).isEqualTo("Great match for backend role.");
        assertThat(captor.getValue().matchedSkills()).contains("Java");
        assertThat(captor.getValue().missingSkills()).isEmpty();
    }

    @Test
    void execute_routerThrows_propagatesException() {
        AgentContext ctx = ctxWithScore(1L, "job-1", 90.0);
        doThrow(new RuntimeException("discord down")).when(notificationChannelRouter).sendMatchAlert(any());

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> step.execute(ctx))
                .isInstanceOf(RuntimeException.class);
    }

    private AgentContext ctxWithScore(Long userId, String jobId, double score) {
        Job job = makeJob(jobId, List.of());
        setId(job, jobId);
        return AgentContext.of(AgentIntent.RESUME_MATCHING, userId)
                .with("scoredJobs", List.of(new ScoredJob(job, score)));
    }

    private Job makeJob(String id, List<JobSkill> requiredSkills) {
        return Job.create(id, JobSource.GREENHOUSE, id, "http://src", "http://apply",
                "Engineer", "Company", "desc", RoleCategory.BACKEND_ENGINEER,
                "KR", RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                requiredSkills, List.of());
    }

    private void setId(Job job, String id) {
        try {
            var field = Job.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(job, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
