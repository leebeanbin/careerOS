package com.careeros.domain.job.entity;

import com.careeros.global.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobTest {

    private Job createJob() {
        return Job.create("raw-1", JobSource.GREENHOUSE, "gh-123",
                "https://example.com/jobs/1", "https://example.com/apply/1",
                "Backend Engineer", "Example Inc.", "Java developer role",
                RoleCategory.BACKEND_ENGINEER, "US",
                RemoteType.REMOTE, EmploymentType.FULL_TIME, ExperienceLevel.JUNIOR,
                List.of(JobSkill.required("Java")), List.of());
    }

    @Test
    void create_setsActiveStatus() {
        Job job = createJob();

        assertThat(job.getStatus()).isEqualTo(JobStatus.ACTIVE);
        assertThat(job.isActive()).isTrue();
        assertThat(job.getConsecutiveMissingRuns()).isEqualTo(0);
    }

    @Test
    void expire_changesStatusToExpired() {
        Job job = createJob();
        job.expire();

        assertThat(job.getStatus()).isEqualTo(JobStatus.EXPIRED);
        assertThat(job.isActive()).isFalse();
    }

    @Test
    void expire_idempotent_whenAlreadyExpired() {
        Job job = createJob();
        job.expire();
        job.expire();

        assertThat(job.getStatus()).isEqualTo(JobStatus.EXPIRED);
    }

    @Test
    void markSeen_resetsConsecutiveMissingRuns() {
        Job job = createJob();
        job.incrementMissingRuns();
        job.incrementMissingRuns();
        job.markSeen("run-1");

        assertThat(job.getConsecutiveMissingRuns()).isEqualTo(0);
        assertThat(job.getLastSeenRunId()).isEqualTo("run-1");
    }

    @Test
    void hasApplyUrl_returnsTrueWhenSet() {
        Job job = createJob();
        assertThat(job.hasApplyUrl()).isTrue();
    }

    @Test
    void assertActive_throwsWhenExpired() {
        Job job = createJob();
        job.expire();

        assertThatThrownBy(job::assertActive)
                .isInstanceOf(DomainException.class);
    }
}
