package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.CandidateGraph;
import com.careeros.domain.candidate.entity.CandidateSkill;
import com.careeros.domain.candidate.entity.EvidenceSet;
import com.careeros.domain.candidate.entity.EvidenceStrength;
import com.careeros.domain.candidate.entity.GraphStatus;
import com.careeros.domain.candidate.entity.SkillEvidence;
import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CandidateGraphBuilderTest {

    @Mock CandidateGraphRepository graphRepository;
    @Mock ResumeRepository resumeRepository;
    @Mock GithubRepositoryAnalysisRepository githubAnalysisRepository;
    @Mock SkillTaxonomyRepository skillTaxonomyRepository;
    @Mock SkillProfileBuilder skillProfileBuilder;
    @Mock ProjectProfileBuilder projectProfileBuilder;
    @Mock RoleFitClassifier roleFitClassifier;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks CandidateGraphBuilder graphBuilder;

    @Test
    void rebuild_fromResume_createsReadyGraph() {
        Resume resume = Resume.create(1L, "cv.pdf", "path.pdf", 100L);
        resume.markAnalyzed(ResumeAnalysisResult.stub());
        setId(resume, "r1");

        when(resumeRepository.getByIdOrThrow("r1")).thenReturn(resume);
        when(skillTaxonomyRepository.findAll()).thenReturn(List.of());
        when(skillProfileBuilder.build(any(), any())).thenReturn(List.of());
        when(projectProfileBuilder.build(any())).thenReturn(List.of());
        when(roleFitClassifier.classify(any(), any())).thenReturn(List.of());
        when(roleFitClassifier.primaryRole(any())).thenReturn(null);
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(graphRepository.save(any())).thenAnswer(inv -> {
            CandidateGraph g = inv.getArgument(0);
            setGraphId(g, "g1");
            return g;
        });

        graphBuilder.rebuild(1L, "r1");

        ArgumentCaptor<CandidateGraph> graphCaptor = ArgumentCaptor.forClass(CandidateGraph.class);
        verify(graphRepository).save(graphCaptor.capture());
        assertThat(graphCaptor.getValue().getStatus()).isEqualTo(GraphStatus.READY);
        assertThat(graphCaptor.getValue().getVersion()).isEqualTo(1);

        ArgumentCaptor<Object> eventCaptor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue()).isInstanceOf(CandidateGraphUpdatedEvent.class);
    }

    @Test
    void rebuild_existingGraph_incrementsVersion() {
        CandidateGraph existing = CandidateGraph.empty(1L);
        existing.applyAnalysis(java.util.List.of(), java.util.List.of(), java.util.List.of(), null);
        setGraphId(existing, "g-existing");

        Resume resume = Resume.create(1L, "cv2.pdf", "path2.pdf", 100L);
        resume.markAnalyzed(ResumeAnalysisResult.stub());
        setId(resume, "r2");

        when(resumeRepository.getByIdOrThrow("r2")).thenReturn(resume);
        when(skillTaxonomyRepository.findAll()).thenReturn(List.of());
        when(skillProfileBuilder.build(any(), any())).thenReturn(List.of());
        when(projectProfileBuilder.build(any())).thenReturn(List.of());
        when(roleFitClassifier.classify(any(), any())).thenReturn(List.of());
        when(roleFitClassifier.primaryRole(any())).thenReturn(null);
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of());
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.of(existing));
        when(graphRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        graphBuilder.rebuild(1L, "r2");

        assertThat(existing.getVersion()).isEqualTo(2);
    }

    @Test
    void rebuild_sameSkillFromResumeAndGithub_combinesEvidence() {
        Resume resume = Resume.create(1L, "cv.pdf", "path.pdf", 100L);
        resume.markAnalyzed(ResumeAnalysisResult.stub());
        setId(resume, "r3");

        CandidateSkill resumeJava = CandidateSkill.of("Java", 0.8, EvidenceStrength.MODERATE,
                EvidenceSet.of(List.of(SkillEvidence.fromResume("resume excerpt", EvidenceStrength.MODERATE))));

        GithubRepositoryAnalysis analysis = GithubRepositoryAnalysis.create(1L, "7", "repo", "user/repo");
        analysis.markAnalyzed(Map.of("Java", EvidenceStrength.STRONG), "hash");

        when(resumeRepository.getByIdOrThrow("r3")).thenReturn(resume);
        when(skillTaxonomyRepository.findAll()).thenReturn(List.of());
        when(skillProfileBuilder.build(any(), any())).thenReturn(List.of(resumeJava));
        when(projectProfileBuilder.build(any())).thenReturn(List.of());
        when(roleFitClassifier.classify(any(), any())).thenReturn(List.of());
        when(roleFitClassifier.primaryRole(any())).thenReturn(null);
        when(githubAnalysisRepository.findAllByUserId(1L)).thenReturn(List.of(analysis));
        when(graphRepository.findByUserId(1L)).thenReturn(Optional.empty());
        when(graphRepository.save(any())).thenAnswer(inv -> {
            CandidateGraph g = inv.getArgument(0);
            setGraphId(g, "g3");
            return g;
        });

        graphBuilder.rebuild(1L, "r3");

        ArgumentCaptor<CandidateGraph> captor = ArgumentCaptor.forClass(CandidateGraph.class);
        verify(graphRepository).save(captor.capture());
        List<CandidateSkill> skills = captor.getValue().getSkills();

        assertThat(skills).hasSize(1);
        CandidateSkill merged = skills.get(0);
        assertThat(merged.getSkillName()).isEqualTo("Java");
        assertThat(merged.getEvidenceSet().getSources()).hasSize(2);
        assertThat(merged.getStrength()).isEqualTo(EvidenceStrength.STRONG);
        // resume(1) + github STRONG(4) = 5
        assertThat(merged.getEvidenceScore()).isEqualTo(5);
    }

    private void setId(Resume r, String id) {
        try {
            Field f = Resume.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(r, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void setGraphId(CandidateGraph g, String id) {
        try {
            Field f = CandidateGraph.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(g, id);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
