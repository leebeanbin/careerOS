package com.careeros.domain.resume.service;

import com.careeros.domain.resume.dto.ResumeDto;
import com.careeros.domain.resume.entity.Resume;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.event.ResumeActivatedEvent;
import com.careeros.domain.resume.event.ResumeAnalyzedEvent;
import com.careeros.domain.resume.event.ResumeUploadedEvent;
import com.careeros.domain.resume.repository.ResumeRepository;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.lock.DistributedLock;
import com.careeros.global.storage.FileStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class ResumeServiceImpl implements ResumeService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final String ALLOWED_CONTENT_TYPE = "application/pdf";
    private static final int MAX_RESUME_COUNT = 10;

    private final ResumeRepository resumeRepository;
    private final FileStorage fileStorage;
    private final ApplicationEventPublisher eventPublisher;

    // TODO [P2]: fileStorage.store() runs inside class-level @Transactional. If DB save fails (rollback),
    //  the already-stored file is orphaned. Fix: store file first (outside tx), then save Resume entity;
    //  on DB failure, delete the uploaded file to prevent storage leak.
    @Override
    public ResumeDto.UploadResponse uploadResume(Long userId, MultipartFile file) {
        validateFile(file);

        if (resumeRepository.countByUserId(userId) >= MAX_RESUME_COUNT) {
            throw new DomainException(ErrorCode.INVALID_REQUEST, "이력서는 최대 " + MAX_RESUME_COUNT + "개까지 등록할 수 있습니다.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new DomainException(ErrorCode.FILE_STORAGE_FAILED, "파일 읽기에 실패했습니다.");
        }

        var stored = fileStorage.store(userId, "resumes", file.getOriginalFilename(), bytes, ALLOWED_CONTENT_TYPE);
        Resume resume = Resume.create(userId, file.getOriginalFilename(), stored.key(), stored.sizeBytes());
        Resume saved = resumeRepository.save(resume);

        eventPublisher.publishEvent(new ResumeUploadedEvent(userId, saved.getId(), MDC.get("traceId")));
        log.debug("Resume uploaded: userId={} resumeId={}", userId, saved.getId());
        return ResumeDto.UploadResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeDto.ListResponse list(Long userId) {
        List<Resume> resumes = resumeRepository.findAllByUserId(userId);
        return ResumeDto.ListResponse.from(resumes);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeDto.DetailResponse getDetail(Long userId, String resumeId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        return ResumeDto.DetailResponse.from(resume);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeDto.AnalysisResponse getAnalysis(Long userId, String resumeId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        return ResumeDto.AnalysisResponse.from(resume);
    }

    @Override
    public ResumeDto.AnalysisResponse confirmProfile(Long userId, String resumeId,
                                                      ResumeDto.ProfileUpdateRequest req) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        List<String> skills = req.workExperiences() == null ? List.of()
                : req.workExperiences().stream()
                        .flatMap(we -> we.skills() == null ? java.util.stream.Stream.empty() : we.skills().stream())
                        .distinct().toList();
        ResumeAnalysisResult updated = ResumeAnalysisResult.of(
                req.basics(), skills,
                req.workExperiences() != null ? req.workExperiences() : List.of(),
                req.educations() != null ? req.educations() : List.of(),
                req.projects() != null ? req.projects() : List.of(),
                List.of());
        resume.confirm(updated);
        resumeRepository.save(resume);
        eventPublisher.publishEvent(new ResumeAnalyzedEvent(userId, resumeId));
        return ResumeDto.AnalysisResponse.from(resume);
    }

    @Override
    @DistributedLock(key = "'lock:resume-active:' + #userId")
    public ResumeDto.SetActiveResponse setActive(Long userId, String resumeId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        resume.activate();

        resumeRepository.deactivateAllByUserIdExcept(userId, resumeId);

        Resume saved = resumeRepository.save(resume);
        eventPublisher.publishEvent(new ResumeActivatedEvent(userId, resumeId));
        return ResumeDto.SetActiveResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeDto.DownloadData downloadResume(Long userId, String resumeId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        byte[] content = fileStorage.retrieve(resume.getStoragePath());
        return new ResumeDto.DownloadData(resume.getFileName(), content);
    }

    @Override
    public void deleteResume(Long userId, String resumeId) {
        Resume resume = resumeRepository.getByIdOrThrow(resumeId);
        resume.assertOwnership(userId);
        if (resume.isActive()) {
            throw new DomainException(ErrorCode.INVALID_RESUME_STATUS, "활성 이력서는 삭제할 수 없습니다.");
        }
        resumeRepository.delete(resume);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DomainException(ErrorCode.INVALID_REQUEST, "파일이 없습니다.");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new DomainException(ErrorCode.RESUME_TOO_LARGE);
        }
        String ct = file.getContentType();
        if (ct == null || !ct.equalsIgnoreCase(ALLOWED_CONTENT_TYPE)) {
            throw new DomainException(ErrorCode.INVALID_RESUME_FORMAT);
        }
    }
}
