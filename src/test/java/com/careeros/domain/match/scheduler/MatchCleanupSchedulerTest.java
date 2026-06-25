package com.careeros.domain.match.scheduler;

import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.match.repository.MatchRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchCleanupSchedulerTest {

    @Mock JobRepository jobRepository;
    @Mock MatchRepository matchRepository;
    @InjectMocks MatchCleanupScheduler scheduler;

    @Test
    void removeMatchesForExpiredJobs_deletesForEachExpiredJob() {
        Job j1 = job("j1");
        Job j2 = job("j2");
        when(jobRepository.findByStatus(JobStatus.EXPIRED)).thenReturn(List.of(j1, j2));

        scheduler.removeMatchesForExpiredJobs();

        verify(matchRepository, times(2)).deleteByJobId(anyString());
    }

    @Test
    void removeMatchesForExpiredJobs_partialFailure_continuesOtherJobs() {
        Job j1 = job("j1");
        Job j2 = job("j2");
        when(jobRepository.findByStatus(JobStatus.EXPIRED)).thenReturn(List.of(j1, j2));
        doThrow(new RuntimeException("mongo error")).when(matchRepository).deleteByJobId("j1");

        scheduler.removeMatchesForExpiredJobs();

        verify(matchRepository).deleteByJobId("j2");
    }

    @Test
    void removeMatchesForExpiredJobs_noExpiredJobs_skips() {
        when(jobRepository.findByStatus(JobStatus.EXPIRED)).thenReturn(List.of());

        scheduler.removeMatchesForExpiredJobs();

        verifyNoInteractions(matchRepository);
    }

    private Job job(String id) {
        Job j = Job.create(id, JobSource.GREENHOUSE, id,
                "http://src", null, "Engineer", "Acme", "desc",
                RoleCategory.BACKEND_ENGINEER, "KR",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(), List.of());
        j.expire();
        try {
            var f = Job.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(j, id);
        } catch (Exception e) { throw new RuntimeException(e); }
        return j;
    }
}
