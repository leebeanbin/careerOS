package com.careeros.domain.job.service;

import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import jakarta.annotation.PostConstruct;
import kr.co.shineware.nlp.komoran.constant.DEFAULT_MODEL;
import kr.co.shineware.nlp.komoran.core.Komoran;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Fallback for when AI job normalization returns no requiredSkills/preferredSkills at all —
 * MatchCalculator gives a job with empty skills a neutral 50 on skillScore+evidenceScore
 * (70% of the weighted formula), so an empty extraction silently produces a
 * plausible-looking-but-meaningless match score. This never runs instead of the AI path,
 * only as a supplement when it comes back empty (see JobNormalizationServiceImpl).
 *
 * Matching is always against the same SkillTaxonomy alias list used everywhere else in the
 * codebase (MongoSkillTaxonomyRepository.findByAliasIgnoreCase) — this keeps precision high
 * regardless of which of the two extraction passes below found a term:
 *
 *  1. Direct boundary-regex match on the raw text — sufficient for English, and for Korean
 *     text where a term is already space-delimited.
 *  2. KOMORAN morphological tokenization, only for Korean-containing text — Korean particles
 *     attach to a term with no space ("쿠버네티스로"), which the boundary regex alone can miss.
 *     KOMORAN is used purely as a tokenization preprocessing step here, not as an independent
 *     skill detector — its output tokens are matched against the exact same alias list.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DeterministicSkillExtractor {

    private static final Pattern HANGUL = Pattern.compile("[\\uAC00-\\uD7A3]");

    private final SkillTaxonomyRepository skillTaxonomyRepository;

    private List<CompiledAlias> compiledAliases;
    private List<String> koreanAliases;
    private Komoran komoran;

    private record CompiledAlias(String skillName, Pattern boundaryPattern) {}

    @PostConstruct
    void init() {
        List<SkillTaxonomy> skills = skillTaxonomyRepository.findAll();
        compiledAliases = skills.stream()
                .flatMap(skill -> skill.getAliases().stream()
                        .map(alias -> new CompiledAlias(skill.getName(), boundaryPattern(alias))))
                .toList();
        // KOMORAN's default dictionary doesn't recognize most tech loanwords (confirmed live:
        // "쿠버네티스" without a user dictionary entry gets split into "쿠버"+"네"+"티스") —
        // feed it every Korean alias as a proper noun so it tokenizes them as single units.
        koreanAliases = skills.stream()
                .flatMap(skill -> skill.getAliases().stream())
                .filter(HANGUL.asPredicate())
                .toList();
        // Komoran itself is lazy-loaded on first Korean-containing description, not at
        // startup — most job postings in this codebase's current sources (Greenhouse/Lever/
        // Ashby/RemoteOK) are English, so paying the model-load cost only when needed is cheaper.
    }

    public List<String> extractSkills(String description) {
        if (description == null || description.isBlank()) return List.of();

        Set<String> found = new LinkedHashSet<>();
        matchAliasesIn(description, found);

        if (HANGUL.matcher(description).find()) {
            for (String token : tokenizeKorean(description)) {
                matchAliasesIn(token, found);
            }
        }

        return List.copyOf(found);
    }

    private void matchAliasesIn(String text, Set<String> found) {
        for (CompiledAlias alias : compiledAliases) {
            if (alias.boundaryPattern().matcher(text).find()) {
                found.add(alias.skillName());
            }
        }
    }

    private List<String> tokenizeKorean(String description) {
        try {
            return getOrInitKomoran().analyze(description).getNouns();
        } catch (Exception e) {
            log.warn("KOMORAN tokenization failed, continuing with regex-only extraction: {}", e.getMessage());
            return List.of();
        }
    }

    private synchronized Komoran getOrInitKomoran() {
        if (komoran == null) {
            Komoran instance = new Komoran(DEFAULT_MODEL.FULL);
            String userDicPath = writeUserDictionary();
            if (userDicPath != null) {
                instance.setUserDic(userDicPath);
            }
            komoran = instance;
        }
        return komoran;
    }

    /** One word + POS tag per line, tab-separated — KOMORAN's required user-dictionary
     *  format. Every Korean skill alias is tagged NNP (proper noun) so terms like
     *  "쿠버네티스" survive as a single token instead of being split at OOV boundaries. */
    private String writeUserDictionary() {
        if (koreanAliases.isEmpty()) return null;
        try {
            Path dicFile = Files.createTempFile("careeros-komoran-userdic-", ".txt");
            dicFile.toFile().deleteOnExit();
            StringBuilder sb = new StringBuilder();
            for (String alias : koreanAliases) {
                sb.append(alias).append('\t').append("NNP").append('\n');
            }
            Files.writeString(dicFile, sb.toString(), StandardCharsets.UTF_8);
            return dicFile.toAbsolutePath().toString();
        } catch (IOException e) {
            log.warn("Failed to write KOMORAN user dictionary, proceeding without it: {}", e.getMessage());
            return null;
        }
    }

    /** Anchors on "not preceded/followed by a letter or digit" rather than \b — \b fails on
     *  aliases ending in a non-word character (C++, .NET, Node.js), and a plain \b boundary
     *  around "Java" would still need this same negative-lookaround to avoid matching inside
     *  "JavaScript" (the exact substring-match bug already fixed once this session in
     *  MongoSkillTaxonomyRepository.findByAliasIgnoreCase). */
    private Pattern boundaryPattern(String alias) {
        String quoted = Pattern.quote(alias);
        return Pattern.compile("(?<![\\p{L}\\p{N}])" + quoted + "(?![\\p{L}\\p{N}])", Pattern.CASE_INSENSITIVE);
    }
}
