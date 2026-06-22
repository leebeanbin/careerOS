package com.careeros.domain.job.service;

import com.careeros.domain.job.entity.*;
import com.careeros.domain.job.repository.JobRepository;
import com.careeros.global.ai.EmbeddingClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobEmbeddingServiceTest {

    @Mock JobRepository jobRepository;
    @Mock EmbeddingClient embeddingClient;
    @InjectMocks JobEmbeddingServiceImpl service;

    private Job stubJob(String id, boolean withEmbedding) {
        Job job = Job.create(id, JobSource.GREENHOUSE, id,
                "https://src", "https://apply",
                "Backend Engineer", "Corp", "Java Spring Boot",
                RoleCategory.BACKEND_ENGINEER, "US",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(JobSkill.required("Java")), List.of());
        if (withEmbedding) {
            job.updateEmbedding(Collections.nCopies(1536, 0.1));
        }
        return job;
    }

    @Test
    void generateAndStore_success_savesEmbedding() {
        Job job = stubJob("job-1", false);
        List<Double> vector = Collections.nCopies(1536, 0.42);
        when(jobRepository.findById("job-1")).thenReturn(Optional.of(job));
        when(embeddingClient.embed(anyString())).thenReturn(vector);
        when(jobRepository.save(any())).thenReturn(job);

        service.generateAndStore("job-1");

        verify(embeddingClient).embed(anyString());
        verify(jobRepository).save(argThat(j -> j.hasEmbedding()));
    }

    @Test
    void generateAndStore_jobNotFound_doesNotCallEmbedding() {
        when(jobRepository.findById("missing")).thenReturn(Optional.empty());

        service.generateAndStore("missing");

        verify(embeddingClient, never()).embed(anyString());
    }

    @Test
    void generateAndStore_embeddingFails_doesNotThrow() {
        Job job = stubJob("job-2", false);
        when(jobRepository.findById("job-2")).thenReturn(Optional.of(job));
        when(embeddingClient.embed(anyString())).thenThrow(new RuntimeException("API error"));

        // must not throw
        service.generateAndStore("job-2");

        verify(jobRepository, never()).save(any());
    }

    @Test
    void findSimilar_jobHasEmbedding_delegatesToRepository() {
        Job job = stubJob("job-3", true);
        Job similar1 = stubJob("job-4", true);
        when(jobRepository.findById("job-3")).thenReturn(Optional.of(job));
        when(jobRepository.findSimilarJobs(any(), eq("job-3"), eq(5))).thenReturn(List.of(similar1));

        List<Job> result = service.findSimilar("job-3", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Backend Engineer");
    }

    @Test
    void findSimilar_jobWithoutEmbedding_returnsEmpty() {
        Job job = stubJob("job-5", false);
        when(jobRepository.findById("job-5")).thenReturn(Optional.of(job));

        List<Job> result = service.findSimilar("job-5", 5);

        assertThat(result).isEmpty();
        verify(jobRepository, never()).findSimilarJobs(any(), any(), anyInt());
    }

    @Test
    void findSimilar_jobNotFound_returnsEmpty() {
        when(jobRepository.findById("not-found")).thenReturn(Optional.empty());

        assertThat(service.findSimilar("not-found", 5)).isEmpty();
    }
}
