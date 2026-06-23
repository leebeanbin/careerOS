package com.careeros.domain.job.service;

import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.repository.ApplyClickRepository;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.domain.job.repository.SavedJobRepository;
import com.careeros.domain.match.repository.MatchRepository;
import com.careeros.global.ai.EmbeddingClient;
import com.careeros.global.common.CursorResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobServiceSemanticSearchTest {

    @Mock JobRepository jobRepository;
    @Mock SavedJobRepository savedJobRepository;
    @Mock ApplyClickRepository applyClickRepository;
    @Mock MatchRepository matchRepository;
    @Mock JobEmbeddingService jobEmbeddingService;
    @Mock EmbeddingClient embeddingClient;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks JobServiceImpl jobService;

    @Test
    void searchJobs_semanticTrue_callsFindSimilarJobs() throws Exception {
        List<Double> embedding = List.of(0.1, 0.2, 0.3);
        Job job = buildJob("j1", "Backend Engineer");
        when(embeddingClient.embed("Java developer")).thenReturn(embedding);
        when(jobRepository.findSimilarJobs(eq(embedding), isNull(), anyInt())).thenReturn(List.of(job));
        when(matchRepository.findByUserIdAndJobIdIn(anyLong(), anyList())).thenReturn(List.of());

        JobSearchQuery query = new JobSearchQuery(
                "Java developer", null, null, null, null, null, null, null, 20, 1L, true);
        CursorResponse<?> result = jobService.searchJobs(query, null);

        assertThat(result.items()).hasSize(1);
        verify(embeddingClient).embed("Java developer");
        verify(jobRepository).findSimilarJobs(any(), isNull(), anyInt());
        verify(jobRepository, never()).searchJobs(any(), any(), anyInt());
    }

    @Test
    void searchJobs_semanticTrue_embeddingFails_fallsBackToTextSearch() throws Exception {
        Job job = buildJob("j1", "Backend Engineer");
        when(embeddingClient.embed(any())).thenThrow(new RuntimeException("OpenAI unavailable"));
        when(jobRepository.searchJobs(any(), any(), anyInt())).thenReturn(List.of(job));

        JobSearchQuery query = new JobSearchQuery(
                "Java developer", null, null, null, null, null, null, null, 20, 1L, true);
        CursorResponse<?> result = jobService.searchJobs(query, null);

        assertThat(result.items()).hasSize(1);
        verify(jobRepository).searchJobs(any(), any(), anyInt());
        verify(jobRepository, never()).findSimilarJobs(any(), any(), anyInt());
    }

    @Test
    void searchJobs_semanticFalse_usesTextSearch() {
        Job job = buildJob("j1", "Backend Engineer");
        when(jobRepository.searchJobs(any(), any(), anyInt())).thenReturn(List.of(job));

        JobSearchQuery query = new JobSearchQuery(
                "Java developer", null, null, null, null, null, null, null, 20, 1L, false);
        jobService.searchJobs(query, null);

        verify(jobRepository).searchJobs(any(), any(), anyInt());
        verifyNoInteractions(embeddingClient);
    }

    @Test
    void searchJobs_semanticTrue_blankKeyword_usesTextSearch() {
        when(jobRepository.searchJobs(any(), any(), anyInt())).thenReturn(List.of());

        JobSearchQuery query = new JobSearchQuery(
                "  ", null, null, null, null, null, null, null, 20, 1L, true);
        jobService.searchJobs(query, null);

        verifyNoInteractions(embeddingClient);
        verify(jobRepository).searchJobs(any(), any(), anyInt());
    }

    private Job buildJob(String id, String title) {
        Job j = Job.create("raw-" + id, JobSource.GREENHOUSE, "src-" + id,
                "https://src.com", "https://apply.com",
                title, "Corp", "desc",
                RoleCategory.BACKEND_ENGINEER, "US",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.JUNIOR,
                List.of(), List.of());
        try {
            Field f = Job.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(j, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return j;
    }
}
