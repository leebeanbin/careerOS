package com.careeros.domain.digest.step;

import com.careeros.domain.digest.repository.JobDigestRecordRepository;
import com.careeros.domain.job.entity.*;
import com.careeros.global.ai.harness.AgentContext;
import com.careeros.global.ai.harness.AgentIntent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeduplicateDigestStepTest {

    @Mock JobDigestRecordRepository jobDigestRecordRepository;
    @InjectMocks DeduplicateDigestStep step;

    @Test
    void execute_alreadySentJobFiltered() {
        Job job1 = mockJob("job-1");
        Job job2 = mockJob("job-2");
        ScoreJobsForAllUsersStep.ScoredJob scored1 = new ScoreJobsForAllUsersStep.ScoredJob(job1, 90.0);
        ScoreJobsForAllUsersStep.ScoredJob scored2 = new ScoreJobsForAllUsersStep.ScoredJob(job2, 85.0);

        when(jobDigestRecordRepository.existsByJobIdAndDigestDate(eq("job-1"), any(LocalDate.class)))
                .thenReturn(true);
        when(jobDigestRecordRepository.existsByJobIdAndDigestDate(eq("job-2"), any(LocalDate.class)))
                .thenReturn(false);

        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("scoresByUser", Map.of(1L, List.of(scored1, scored2)));

        AgentContext result = step.execute(ctx);

        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> deduped = result.get("dedupedScores");
        assertThat(deduped).isNotNull();
        assertThat(deduped.get(1L)).hasSize(1);
        assertThat(deduped.get(1L).get(0).job().getId()).isEqualTo("job-2");
    }

    @Test
    void execute_allJobsAlreadySent_userExcluded() {
        Job job = mockJob("job-1");
        ScoreJobsForAllUsersStep.ScoredJob scored = new ScoreJobsForAllUsersStep.ScoredJob(job, 90.0);
        when(jobDigestRecordRepository.existsByJobIdAndDigestDate(eq("job-1"), any(LocalDate.class)))
                .thenReturn(true);

        AgentContext ctx = AgentContext.of(AgentIntent.DAILY_DIGEST, null)
                .with("scoresByUser", Map.of(1L, List.of(scored)));

        AgentContext result = step.execute(ctx);

        Map<Long, List<ScoreJobsForAllUsersStep.ScoredJob>> deduped = result.get("dedupedScores");
        assertThat(deduped).doesNotContainKey(1L);
    }

    private Job mockJob(String id) {
        Job job = Job.create(id, JobSource.GREENHOUSE, id, "http://src", "http://apply",
                "Engineer", "Company", "desc", RoleCategory.BACKEND_ENGINEER,
                "KR", RemoteType.REMOTE, EmploymentType.FULL_TIME,
                ExperienceLevel.MID, List.of(), List.of());
        try {
            var field = Job.class.getDeclaredField("id");
            field.setAccessible(true);
            field.set(job, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return job;
    }
}
