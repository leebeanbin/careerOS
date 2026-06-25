package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.JobDto;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.event.ApplyClickedEvent;
import com.careeros.domain.job.repository.ApplyClickRepository;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.job.repository.SavedJobRepository;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.common.CursorResponse;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock JobRepository jobRepository;
    @Mock SavedJobRepository savedJobRepository;
    @Mock ApplyClickRepository applyClickRepository;
    @Mock MatchRepository matchRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks JobServiceImpl jobService;

    private Job buildJob(String id, String title) {
        Job j = Job.create("raw-1", JobSource.GREENHOUSE, "src-" + id,
                "https://src.com", "https://apply.com",
                title, "Corp", "desc",
                RoleCategory.BACKEND_ENGINEER, "US",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.JUNIOR,
                List.of(JobSkill.required("Java")), List.of());
        setId(j, id);
        return j;
    }

    @Test
    void searchJobs_noCursor_returnsItems() {
        Job j1 = buildJob("id1", "Backend Engineer");
        Job j2 = buildJob("id2", "Frontend Engineer");

        when(jobRepository.searchJobs(any(), any(), anyInt())).thenReturn(List.of(j1, j2));

        JobSearchQuery query = new JobSearchQuery(null, null, null, null, null, null, null, null, 20);
        CursorResponse<JobDto.SearchItem> result = jobService.searchJobs(query, null);

        assertThat(result.items()).hasSize(2);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.nextCursor()).isNull();
    }

    @Test
    void searchJobs_hasNextPage_returnsCursor() {
        // Requesting size=2, fetching 3 means hasNext=true
        List<Job> jobs = List.of(
                buildJob("a", "Job A"), buildJob("b", "Job B"), buildJob("c", "Job C"));

        when(jobRepository.searchJobs(any(), any(), anyInt())).thenReturn(jobs);

        JobSearchQuery query = new JobSearchQuery(null, null, null, null, null, null, null, null, 2);
        CursorResponse<JobDto.SearchItem> result = jobService.searchJobs(query, null);

        assertThat(result.items()).hasSize(2);
        assertThat(result.hasNext()).isTrue();
        assertThat(result.nextCursor()).isNotNull();
    }

    @Test
    void getJob_returnsDetailResponse() {
        Job job = buildJob("job-1", "Backend Engineer");
        when(jobRepository.getByIdOrThrow("job-1")).thenReturn(job);
        when(matchRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.empty());

        JobDto.DetailResponse detail = jobService.getJob("job-1", 1L);

        assertThat(detail.jobId()).isEqualTo("job-1");
        assertThat(detail.title()).isEqualTo("Backend Engineer");
        assertThat(detail.company().name()).isEqualTo("Corp");
        assertThat(detail.requiredSkills()).hasSize(1);
        assertThat(detail.requiredSkills().get(0).skillName()).isEqualTo("Java");
    }

    @Test
    void getJob_notFound_throwsDomainException() {
        when(jobRepository.getByIdOrThrow(anyString()))
                .thenThrow(new DomainException(ErrorCode.JOB_NOT_FOUND));

        assertThatThrownBy(() -> jobService.getJob("missing", 1L))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void recordApplyClick_returnsApplyUrl() {
        Job job = buildJob("job-2", "DevOps Engineer");
        when(jobRepository.getByIdOrThrow("job-2")).thenReturn(job);
        when(applyClickRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        JobDto.ApplyClickResponse response = jobService.recordApplyClick("job-2", 1L);

        assertThat(response.jobId()).isEqualTo("job-2");
        assertThat(response.applyUrl()).isEqualTo("https://apply.com");
    }

    @Test
    void recordApplyClick_persistsClickAndPublishesEvent() {
        Job job = buildJob("job-5", "Backend Engineer");
        when(jobRepository.getByIdOrThrow("job-5")).thenReturn(job);
        when(applyClickRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        jobService.recordApplyClick("job-5", 99L);

        verify(applyClickRepository).save(any(ApplyClick.class));
        verify(eventPublisher).publishEvent(any(ApplyClickedEvent.class));
    }

    @Test
    void recordApplyClick_expiredJob_throws() {
        Job job = buildJob("job-3", "Expired Job");
        job.expire();
        when(jobRepository.getByIdOrThrow("job-3")).thenReturn(job);

        assertThatThrownBy(() -> jobService.recordApplyClick("job-3", 1L))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void saveJob_newSave_succeeds() {
        Job job = buildJob("job-1", "Backend Engineer");
        when(jobRepository.getByIdOrThrow("job-1")).thenReturn(job);
        when(savedJobRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.empty());
        when(savedJobRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        jobService.saveJob("job-1", 1L);

        verify(savedJobRepository).save(any(SavedJob.class));
    }

    @Test
    void saveJob_duplicate_throwsDomainException() {
        Job job = buildJob("job-1", "Backend Engineer");
        SavedJob existing = SavedJob.of(1L, "job-1");
        when(jobRepository.getByIdOrThrow("job-1")).thenReturn(job);
        when(savedJobRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> jobService.saveJob("job-1", 1L))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void unsaveJob_exists_removes() {
        SavedJob saved = SavedJob.of(1L, "job-1");
        when(savedJobRepository.findByUserIdAndJobId(1L, "job-1")).thenReturn(Optional.of(saved));

        jobService.unsaveJob("job-1", 1L);

        verify(savedJobRepository).delete(saved);
    }

    @Test
    void getSavedJobs_returnsMappedItems() {
        Job job = buildJob("job-1", "Backend Engineer");
        SavedJob saved = SavedJob.of(1L, "job-1");
        when(savedJobRepository.findByUserIdWithCursor(1L, null, 21)).thenReturn(List.of(saved));
        when(jobRepository.findByIds(List.of("job-1"))).thenReturn(List.of(job));
        when(matchRepository.findByUserIdAndJobIdIn(1L, List.of("job-1"))).thenReturn(List.of());

        var result = jobService.getSavedJobs(1L, null, 20);

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).title()).isEqualTo("Backend Engineer");
    }

    @Test
    void getSavedJobs_hasNextPage_returnsCursorAndHasNext() {
        // Request size=2, return 3 items → hasNext=true
        Job j1 = buildJob("j1", "E1");
        Job j2 = buildJob("j2", "E2");
        Job j3 = buildJob("j3", "E3");
        SavedJob s1 = SavedJob.of(1L, "j1");
        SavedJob s2 = SavedJob.of(1L, "j2");
        SavedJob s3 = SavedJob.of(1L, "j3");
        when(savedJobRepository.findByUserIdWithCursor(1L, null, 3)).thenReturn(List.of(s1, s2, s3));
        when(jobRepository.findByIds(any())).thenReturn(List.of(j1, j2));
        when(matchRepository.findByUserIdAndJobIdIn(any(), any())).thenReturn(List.of());

        var result = jobService.getSavedJobs(1L, null, 2);

        assertThat(result.hasNext()).isTrue();
        assertThat(result.items()).hasSize(2);
    }

    private void setId(Job job, String id) {
        try {
            Field f = Job.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(job, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
