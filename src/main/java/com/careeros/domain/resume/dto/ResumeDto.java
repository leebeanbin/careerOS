package com.careeros.domain.resume.dto;

import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.entity.ResumeStatus;

import java.time.LocalDateTime;
import java.util.List;

public class ResumeDto {

    public record UploadResponse(String resumeId, ResumeStatus status, boolean analysisQueued) {
        public static UploadResponse from(Resume resume) {
            return new UploadResponse(resume.getId(), resume.getStatus(), true);
        }
    }

    public record ListItem(
            String resumeId,
            String fileName,
            ResumeStatus status,
            boolean active,
            LocalDateTime createdAt
    ) {
        public static ListItem from(Resume r) {
            return new ListItem(r.getId(), r.getFileName(), r.getStatus(), r.isActive(), r.getCreatedAt());
        }
    }

    public record ListResponse(List<ListItem> items) {
        public static ListResponse from(List<Resume> resumes) {
            return new ListResponse(resumes.stream().map(ListItem::from).toList());
        }
    }

    public record DetailResponse(
            String resumeId,
            String fileName,
            ResumeStatus status,
            boolean active,
            long fileSizeBytes,
            String failureReason,
            LocalDateTime updatedAt
    ) {
        public static DetailResponse from(Resume r) {
            return new DetailResponse(r.getId(), r.getFileName(), r.getStatus(),
                    r.isActive(), r.getFileSizeBytes(), r.getFailureReason(), r.getUpdatedAt());
        }
    }

    public record AnalysisResponse(
            String resumeId,
            ResumeStatus status,
            ResumeAnalysisResult.Basics basics,
            List<String> skills,
            List<ResumeAnalysisResult.WorkExperience> workExperiences,
            List<ResumeAnalysisResult.Education> educations,
            List<ResumeAnalysisResult.ProjectSummary> projects,
            List<String> warnings
    ) {
        public static AnalysisResponse from(Resume r) {
            ResumeAnalysisResult result = r.getAnalysisResult();
            if (result == null) {
                return new AnalysisResponse(r.getId(), r.getStatus(),
                        null, List.of(), List.of(), List.of(), List.of(), List.of());
            }
            return new AnalysisResponse(r.getId(), r.getStatus(),
                    result.getBasics(),
                    result.getExtractedSkillNames(),
                    result.getWorkExperiences(),
                    result.getEducations(),
                    result.getProjects(),
                    result.getWarnings());
        }
    }

    public record ProfileUpdateRequest(
            ResumeAnalysisResult.Basics basics,
            List<ResumeAnalysisResult.WorkExperience> workExperiences,
            List<ResumeAnalysisResult.Education> educations,
            List<ResumeAnalysisResult.ProjectSummary> projects
    ) {}

    public record SetActiveResponse(String resumeId, boolean active) {
        public static SetActiveResponse from(Resume r) {
            return new SetActiveResponse(r.getId(), r.isActive());
        }
    }

    public record LayoutReviewResponse(
            String resumeId,
            String overallRating,
            List<String> strengths,
            List<String> improvements,
            boolean atsCompatible,
            String aiModel
    ) {}

    public record DownloadData(String fileName, byte[] content) {}
}
