package com.careeros.domain.resume.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResumeAnalysisResult {

    private List<String> extractedSkillNames;
    private List<WorkExperience> workExperiences;
    private List<Education> educations;
    private List<ProjectSummary> projects;
    private List<String> warnings;
    private LocalDateTime analyzedAt;

    public static ResumeAnalysisResult of(
            List<String> extractedSkillNames,
            List<WorkExperience> workExperiences,
            List<Education> educations,
            List<ProjectSummary> projects,
            List<String> warnings) {
        ResumeAnalysisResult r = new ResumeAnalysisResult();
        r.extractedSkillNames = extractedSkillNames != null ? extractedSkillNames : List.of();
        r.workExperiences = workExperiences != null ? workExperiences : List.of();
        r.educations = educations != null ? educations : List.of();
        r.projects = projects != null ? projects : List.of();
        r.warnings = warnings != null ? warnings : List.of();
        r.analyzedAt = LocalDateTime.now();
        return r;
    }

    public static ResumeAnalysisResult stub() {
        return of(
                List.of("Java", "Spring Boot", "PostgreSQL"),
                List.of(new WorkExperience("스텁 컴퍼니", "백엔드 개발자", "2022-01", "2024-01", List.of("Java", "Spring"))),
                List.of(new Education("한국대학교", "컴퓨터공학", "학사", "2022-02")),
                List.of(),
                List.of()
        );
    }

    public record WorkExperience(
            String companyName,
            String title,
            String startDate,
            String endDate,
            List<String> skills
    ) {}

    public record Education(
            String institution,
            String degree,
            String major,
            String graduationDate
    ) {}

    public record ProjectSummary(
            String name,
            String description,
            List<String> skills
    ) {}
}
