package com.careeros.domain.resume.service;

import com.careeros.domain.resume.dto.ResumeDto;
import org.springframework.web.multipart.MultipartFile;

public interface ResumeService {
    ResumeDto.UploadResponse uploadResume(Long userId, MultipartFile file);
    ResumeDto.ListResponse list(Long userId);
    ResumeDto.DetailResponse getDetail(Long userId, String resumeId);
    ResumeDto.AnalysisResponse getAnalysis(Long userId, String resumeId);
    ResumeDto.AnalysisResponse confirmProfile(Long userId, String resumeId, ResumeDto.ProfileUpdateRequest request);
    ResumeDto.SetActiveResponse setActive(Long userId, String resumeId);
    void deleteResume(Long userId, String resumeId);
    ResumeDto.DownloadData downloadResume(Long userId, String resumeId);
}
