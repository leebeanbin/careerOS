package com.careeros.domain.job.service;

import com.careeros.domain.taxonomy.entity.SkillTaxonomy;
import com.careeros.domain.taxonomy.repository.SkillTaxonomyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeterministicSkillExtractorTest {

    @Mock SkillTaxonomyRepository skillTaxonomyRepository;

    private DeterministicSkillExtractor extractor;

    @BeforeEach
    void setUp() {
        when(skillTaxonomyRepository.findAll()).thenReturn(List.of(
                SkillTaxonomy.of("skill_java", "Java", List.of("java"), "LANGUAGE", List.of(), 0.5),
                SkillTaxonomy.of("skill_javascript", "JavaScript", List.of("javascript", "js"), "LANGUAGE", List.of(), 0.5),
                SkillTaxonomy.of("skill_cpp", "C++", List.of("c++"), "LANGUAGE", List.of(), 0.5),
                SkillTaxonomy.of("skill_dotnet", ".NET", List.of(".net"), "FRAMEWORK", List.of(), 0.5),
                SkillTaxonomy.of("skill_k8s", "Kubernetes", List.of("kubernetes", "쿠버네티스"), "DEVOPS", List.of(), 0.5),
                SkillTaxonomy.of("skill_docker", "Docker", List.of("docker"), "DEVOPS", List.of(), 0.5)
        ));
        extractor = new DeterministicSkillExtractor(skillTaxonomyRepository);
        ReflectionTestUtils.invokeMethod(extractor, "init");
    }

    @Test
    void extractSkills_englishText_findsKnownSkills() {
        List<String> result = extractor.extractSkills("We use Java and Docker in production.");

        assertThat(result).containsExactlyInAnyOrder("Java", "Docker");
    }

    @Test
    void extractSkills_javaScriptText_doesNotFalselyMatchJava() {
        // regression case: this exact substring-match bug was fixed once already this
        // session in MongoSkillTaxonomyRepository.findByAliasIgnoreCase
        List<String> result = extractor.extractSkills("Experience with JavaScript and modern frontend tooling.");

        assertThat(result).containsExactly("JavaScript");
        assertThat(result).doesNotContain("Java");
    }

    @Test
    void extractSkills_specialCharacterAliases_matchCorrectly() {
        List<String> result = extractor.extractSkills("Backend in C++ and some .NET services.");

        assertThat(result).containsExactlyInAnyOrder("C++", ".NET");
    }

    @Test
    void extractSkills_koreanParticleAttached_caughtViaKomoranTokenization() {
        // "쿠버네티스로" has no space before the "로" particle — a plain boundary regex on
        // the raw text would fail here since Hangul syllables are \p{L}; KOMORAN tokenizes
        // "쿠버네티스" as its own noun morpheme, separate from the particle.
        List<String> result = extractor.extractSkills("쿠버네티스로 배포 자동화 경험이 있습니다.");

        assertThat(result).contains("Kubernetes");
    }

    @Test
    void extractSkills_noKnownSkills_returnsEmpty() {
        List<String> result = extractor.extractSkills("We are looking for a passionate team player.");

        assertThat(result).isEmpty();
    }

    @Test
    void extractSkills_blankText_returnsEmpty() {
        assertThat(extractor.extractSkills("")).isEmpty();
        assertThat(extractor.extractSkills(null)).isEmpty();
    }
}
