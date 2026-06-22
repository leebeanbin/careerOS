package com.careeros.domain.candidate.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CandidateGraphTest {

    @Test
    void empty_graph_hasVersionZeroAndEmptyStatus() {
        CandidateGraph graph = CandidateGraph.empty(1L);

        assertThat(graph.getVersion()).isEqualTo(0);
        assertThat(graph.getStatus()).isEqualTo(GraphStatus.EMPTY);
        assertThat(graph.getSkills()).isEmpty();
    }

    @Test
    void applyAnalysis_bumpsVersionAndSetsReady() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        List<CandidateSkill> skills = List.of(
                CandidateSkill.of("Java", 0.9, EvidenceStrength.STRONG,
                        EvidenceSet.of(List.of(SkillEvidence.fromResume("Java 경력", EvidenceStrength.STRONG))))
        );

        graph.applyAnalysis(skills, List.of(), List.of(), "백엔드");

        assertThat(graph.getVersion()).isEqualTo(1);
        assertThat(graph.getStatus()).isEqualTo(GraphStatus.READY);
        assertThat(graph.getSkills()).hasSize(1);
        assertThat(graph.getPrimaryRoleCategory()).isEqualTo("백엔드");
    }

    @Test
    void applyAnalysis_twice_versionIncrementsMonotonically() {
        CandidateGraph graph = CandidateGraph.empty(1L);
        graph.applyAnalysis(List.of(), List.of(), List.of(), null);
        graph.applyAnalysis(List.of(), List.of(), List.of(), null);

        assertThat(graph.getVersion()).isEqualTo(2);
    }

    @Test
    void assertOwnership_wrongUser_throwsForbidden() {
        CandidateGraph graph = CandidateGraph.empty(1L);

        assertThatThrownBy(() -> graph.assertOwnership(2L))
                .isInstanceOf(DomainException.class)
                .satisfies(e -> assertThat(((DomainException) e).getErrorCode())
                        .isEqualTo(ErrorCode.FORBIDDEN));
    }
}
