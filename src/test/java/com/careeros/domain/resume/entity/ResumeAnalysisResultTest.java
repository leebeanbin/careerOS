package com.careeros.domain.resume.entity;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ResumeAnalysisResultTest {

    @Test
    void of_factory_stores_basics_with_all_fields() {
        var basics = new ResumeAnalysisResult.Basics(
                "홍길동", "hong@example.com", "010-1234-5678",
                "백엔드 개발자 5년 경력", "백엔드 개발자",
                List.of("https://github.com/hong"));

        var result = ResumeAnalysisResult.of(
                basics, List.of("Java"), List.of(), List.of(), List.of(), List.of());

        assertThat(result.getBasics()).isNotNull();
        assertThat(result.getBasics().name()).isEqualTo("홍길동");
        assertThat(result.getBasics().email()).isEqualTo("hong@example.com");
        assertThat(result.getBasics().targetRole()).isEqualTo("백엔드 개발자");
        assertThat(result.getBasics().links()).containsExactly("https://github.com/hong");
    }

    @Test
    void basics_links_defaults_to_empty_list_when_null() {
        var basics = new ResumeAnalysisResult.Basics(
                "홍길동", "hong@example.com", null, null, null, null);

        assertThat(basics.links()).isNotNull().isEmpty();
    }

    @Test
    void workExperience_contains_description_field() {
        var exp = new ResumeAnalysisResult.WorkExperience(
                "스텁컴퍼니", "백엔드 개발자", "2022-01", "2024-01",
                "Spring Boot 기반 API 개발", List.of("Java"));

        assertThat(exp.description()).isEqualTo("Spring Boot 기반 API 개발");
    }

    @Test
    void of_factory_stores_description_in_work_experience() {
        var basics = new ResumeAnalysisResult.Basics("이름", "email@test.com", null, null, null, null);
        var exp = new ResumeAnalysisResult.WorkExperience(
                "컴퍼니", "개발자", "2022-01", "2023-01",
                "마이크로서비스 개발", List.of());

        var result = ResumeAnalysisResult.of(basics, List.of("Java"), List.of(exp), List.of(), List.of(), List.of());

        assertThat(result.getWorkExperiences().get(0).description()).isEqualTo("마이크로서비스 개발");
    }

    @Test
    void stub_returns_non_null_basics_with_non_blank_name() {
        var stub = ResumeAnalysisResult.stub();

        assertThat(stub.getBasics()).isNotNull();
        assertThat(stub.getBasics().name()).isNotBlank();
        assertThat(stub.getBasics().email()).isNotBlank();
    }
}
