package com.careeros.domain.candidate.service;

import com.careeros.domain.candidate.entity.*;
import com.careeros.domain.candidate.event.CandidateGraphUpdatedEvent;
import com.careeros.domain.candidate.repository.CandidateGraphRepository;
import com.careeros.domain.github.entity.GithubRepositoryAnalysis;
import com.careeros.domain.github.repository.GithubRepositoryAnalysisRepository;
import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import com.careeros.global.ai.EmbeddingClient;
import com.careeros.global.lock.DistributedLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class CandidateGraphBuilder {

    private final CandidateGraphRepository graphRepository;
    private final ResumeRepository resumeRepository;
    private final GithubRepositoryAnalysisRepository githubAnalysisRepository;
    private final SkillTaxonomyRepository skillTaxonomyRepository;
    private final SkillProfileBuilder skillProfileBuilder;
    private final ProjectProfileBuilder projectProfileBuilder;
    private final RoleFitClassifier roleFitClassifier;
    private final ApplicationEventPublisher eventPublisher;
    private final EmbeddingClient embeddingClient;

    // AOP ordering resolved: DistributedLockAspect is pinned @Order(0), outer to @Transactional.
    @DistributedLock(key = "'lock:rebuild:' + #userId", leaseTime = 60000)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void rebuild(Long userId, String resumeId) {
        ResumeAnalysisResult analysisResult = null;

        if (resumeId != null) {
            Resume resume = resumeRepository.getByIdOrThrow(resumeId);
            analysisResult = resume.getAnalysisResult();
        } else {
            var activeResume = resumeRepository.findActiveByUserId(userId);
            if (activeResume.isPresent()) {
                analysisResult = activeResume.get().getAnalysisResult();
            }
        }

        // ponytail: load taxonomy once per rebuild — 32 skills, no need for per-skill queries
        Map<String, String> aliasToId = new HashMap<>();
        skillTaxonomyRepository.findAll().forEach(t ->
                t.getAliases().forEach(alias -> aliasToId.put(alias.toLowerCase(), t.getSkillId())));

        List<CandidateSkill> resumeSkills = skillProfileBuilder.build(analysisResult, aliasToId);
        List<CandidateSkill> githubSkills = buildGithubSkills(userId, aliasToId);
        List<CandidateSkill> skills = mergeSkills(resumeSkills, githubSkills);

        List<CandidateProject> projects = projectProfileBuilder.build(analysisResult);
        String targetRole = analysisResult != null && analysisResult.getBasics() != null
                ? analysisResult.getBasics().targetRole() : null;
        List<RoleFitProfile> roleFits = roleFitClassifier.classify(skills, targetRole);
        String primaryRole = roleFitClassifier.primaryRole(roleFits);

        CandidateGraph graph = graphRepository.findByUserId(userId)
                .orElseGet(() -> CandidateGraph.empty(userId));

        graph.applyAnalysis(skills, projects, roleFits, primaryRole);
        generateEmbedding(graph, skills, primaryRole);
        CandidateGraph saved = graphRepository.save(graph);

        eventPublisher.publishEvent(new CandidateGraphUpdatedEvent(userId, saved.getId(), saved.getVersion()));
        log.info("CandidateGraph rebuilt: userId={} version={}", userId, saved.getVersion());
    }

    private void generateEmbedding(CandidateGraph graph, List<CandidateSkill> skills, String primaryRole) {
        try {
            StringBuilder sb = new StringBuilder();
            if (primaryRole != null) sb.append("Role: ").append(primaryRole).append(". ");
            if (!skills.isEmpty()) {
                sb.append("Skills: ");
                skills.stream().limit(30).forEach(s -> sb.append(s.getSkillName()).append(" "));
            }
            String input = sb.toString().strip();
            if (input.isBlank()) return;
            // model id in the key: switching embedding models (= dimensions) must
            // invalidate cached vectors, or old-dim embeddings survive the migration
            String inputHash = com.careeros.global.common.ContentHash.sha256(
                    embeddingClient.embedModel() + "|" + input);
            // graph rebuilds fire on every resume/github change — skip the embedding
            // API call when the skills/role text is byte-identical to last time
            if (graph.isEmbeddingCurrent(inputHash)) {
                log.debug("Embedding unchanged for userId={}, skipping embed call", graph.getUserId());
                return;
            }
            graph.updateEmbedding(embeddingClient.embed(input), inputHash);
        } catch (Exception e) {
            log.warn("Candidate graph embedding failed for userId={}: {}", graph.getUserId(), e.getMessage());
        }
    }

    private List<CandidateSkill> buildGithubSkills(Long userId, Map<String, String> aliasToId) {
        List<GithubRepositoryAnalysis> analyses = githubAnalysisRepository.findAllByUserId(userId);
        // accumulate evidence from every repo, then derive strength from the full set —
        // dropping earlier repos' evidence would understate evidenceScore for broad skills
        Map<String, List<SkillEvidence>> evidenceBySkill = new LinkedHashMap<>();
        Map<String, String> displayName = new LinkedHashMap<>();
        for (GithubRepositoryAnalysis analysis : analyses) {
            if (analysis.getSkills() == null) continue;
            String repoName = analysis.getFullName();
            for (String skillName : analysis.getSkills()) {
                String key = skillName.toLowerCase();
                EvidenceStrength strength = analysis.getStrengthFor(skillName);
                evidenceBySkill.computeIfAbsent(key, k -> new ArrayList<>())
                        .add(SkillEvidence.fromGithub(repoName, strength));
                displayName.putIfAbsent(key, skillName);
            }
        }
        return evidenceBySkill.entrySet().stream()
                .map(e -> {
                    EvidenceSet evidenceSet = EvidenceSet.of(e.getValue());
                    return CandidateSkill.withTaxonomy(displayName.get(e.getKey()),
                            aliasToId.get(e.getKey()), 0.6, evidenceSet.dominantStrength(), evidenceSet);
                })
                .toList();
    }

    private List<CandidateSkill> mergeSkills(List<CandidateSkill> resumeSkills, List<CandidateSkill> githubSkills) {
        Map<String, CandidateSkill> merged = new LinkedHashMap<>();
        resumeSkills.forEach(s -> merged.put(s.getSkillName().toLowerCase(), s));
        for (CandidateSkill githubSkill : githubSkills) {
            String key = githubSkill.getSkillName().toLowerCase();
            if (merged.containsKey(key)) {
                merged.put(key, combineEvidence(merged.get(key), githubSkill));
            } else {
                merged.put(key, githubSkill);
            }
        }
        return List.copyOf(merged.values());
    }

    private CandidateSkill combineEvidence(CandidateSkill base, CandidateSkill github) {
        List<SkillEvidence> combined = new ArrayList<>(sourcesOf(base));
        combined.addAll(sourcesOf(github));
        EvidenceSet mergedSet = EvidenceSet.of(combined);
        return CandidateSkill.withTaxonomy(
                base.getSkillName(), base.getTaxonomyId(),
                Math.max(base.getConfidence(), github.getConfidence()),
                mergedSet.dominantStrength(),
                mergedSet);
    }

    private List<SkillEvidence> sourcesOf(CandidateSkill skill) {
        return skill.getEvidenceSet() != null && skill.getEvidenceSet().getSources() != null
                ? skill.getEvidenceSet().getSources() : List.of();
    }
}
