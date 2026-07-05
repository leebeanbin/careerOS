package com.careeros.domain.job.repository;

import com.careeros.BaseIntegrationTest;
import com.careeros.domain.job.dto.JobSearchQuery;
import com.careeros.domain.job.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class MongoJobRepositoryTest extends BaseIntegrationTest {

    @Autowired MongoTemplate mongoTemplate;
    @Autowired MongoJobRepository repository;

    @BeforeEach
    void cleanUp() {
        mongoTemplate.dropCollection(Job.class);
    }

    private Job activeJob(String rawId, String title, String company, String country,
                          RoleCategory role, RemoteType remote) {
        return Job.create(rawId, JobSource.GREENHOUSE, rawId,
                "https://src.com", "https://apply.com",
                title, company, "We are looking for a software engineer.",
                role, country, remote, EmploymentType.FULL_TIME, ExperienceLevel.MID,
                List.of(JobSkill.required("Java")), List.of());
    }

    @Test
    void searchJobs_byKeyword_findsMatchingTitle() {
        repository.save(activeJob("r1", "Backend Engineer", "Stripe", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));
        repository.save(activeJob("r2", "Frontend Developer", "Naver", "KR",
                RoleCategory.FRONTEND_ENGINEER, RemoteType.HYBRID));

        JobSearchQuery query = new JobSearchQuery("Backend", null, null, null, null, null, null, null, 10);
        List<Job> result = repository.searchJobs(query, null, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Backend Engineer");
    }

    @Test
    void searchJobs_byCountry_filtersCorrectly() {
        repository.save(activeJob("r3", "Engineer A", "Corp A", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));
        repository.save(activeJob("r4", "Engineer B", "Corp B", "KR",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));

        JobSearchQuery query = new JobSearchQuery(null, "KR", null, null, null, null, null, null, 10);
        List<Job> result = repository.searchJobs(query, null, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getCountry()).isEqualTo("KR");
    }

    @Test
    void searchJobs_expiredJobExcluded() {
        Job active = activeJob("r5", "Active Job", "Corp", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE);
        repository.save(active);

        Job expired = activeJob("r6", "Expired Job", "Corp", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE);
        expired.expire();
        repository.save(expired);

        JobSearchQuery query = new JobSearchQuery(null, null, null, null, null, null, null, null, 10);
        List<Job> result = repository.searchJobs(query, null, 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Active Job");
    }

    @Test
    void searchJobs_cursorPagination_stableOrdering() {
        for (int i = 1; i <= 5; i++) {
            repository.save(activeJob("r-page-" + i, "Job " + i, "Corp", "US",
                    RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));
        }

        JobSearchQuery query = new JobSearchQuery(null, null, null, null, null, null, null, null, 10);
        List<Job> firstPage = repository.searchJobs(query, null, 3);

        assertThat(firstPage).hasSize(3);
        String lastId = firstPage.get(2).getId();

        List<Job> secondPage = repository.searchJobs(query, lastId, 3);
        assertThat(secondPage).hasSizeLessThanOrEqualTo(2);

        List<String> firstIds = firstPage.stream().map(Job::getId).toList();
        secondPage.forEach(j -> assertThat(firstIds).doesNotContain(j.getId()));
    }

    @Test
    void findBySourceAndSourceJobId_returnsExisting() {
        repository.save(activeJob("src-unique-1", "Backend Engineer", "Corp", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));

        Optional<Job> result = repository.findBySourceAndSourceJobId(
                JobSource.GREENHOUSE.name(), "src-unique-1");

        assertThat(result).isPresent();
        assertThat(result.get().getTitle()).isEqualTo("Backend Engineer");
    }

    @Test
    void findBySourceAndSourceJobId_notFound_returnsEmpty() {
        Optional<Job> result = repository.findBySourceAndSourceJobId("GREENHOUSE", "nonexistent");

        assertThat(result).isEmpty();
    }

    @Test
    void findByIds_returnsMatchingJobs() {
        Job j1 = repository.save(activeJob("bulk-1", "Job One", "Corp A", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));
        Job j2 = repository.save(activeJob("bulk-2", "Job Two", "Corp B", "US",
                RoleCategory.FRONTEND_ENGINEER, RemoteType.HYBRID));
        repository.save(activeJob("bulk-3", "Job Three", "Corp C", "US",
                RoleCategory.DEVOPS_ENGINEER, RemoteType.ON_SITE));

        List<Job> result = repository.findByIds(List.of(j1.getId(), j2.getId()));

        assertThat(result).hasSize(2);
        assertThat(result).extracting(Job::getTitle).containsExactlyInAnyOrder("Job One", "Job Two");
    }

    @Test
    void findByIds_emptyInput_returnsEmpty() {
        List<Job> result = repository.findByIds(List.of());
        assertThat(result).isEmpty();
    }

    @Test
    void findActiveForDiscovery_withCategoryFilter_excludesUnknownAndOtherCategories() {
        repository.save(activeJob("disc-1", "Backend Role", "Corp", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));
        repository.save(activeJob("disc-2", "Frontend Role", "Corp", "US",
                RoleCategory.FRONTEND_ENGINEER, RemoteType.REMOTE));
        repository.save(activeJob("disc-3", "Unclassified Role", "Corp", "US",
                RoleCategory.UNKNOWN, RemoteType.REMOTE));

        List<Job> result = repository.findActiveForDiscovery(List.of(RoleCategory.BACKEND_ENGINEER), 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Backend Role");
    }

    @Test
    void findActiveForDiscovery_noCategoryFilter_stillExcludesUnknown() {
        repository.save(activeJob("disc-4", "Backend Role", "Corp", "US",
                RoleCategory.BACKEND_ENGINEER, RemoteType.REMOTE));
        repository.save(activeJob("disc-5", "Unclassified Role", "Corp", "US",
                RoleCategory.UNKNOWN, RemoteType.REMOTE));

        // empty filter list = "ambiguous candidate, scan broadly" fallback — must NOT
        // mean "include jobs that failed to classify at all"
        List<Job> result = repository.findActiveForDiscovery(List.of(), 10);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTitle()).isEqualTo("Backend Role");
    }
}
