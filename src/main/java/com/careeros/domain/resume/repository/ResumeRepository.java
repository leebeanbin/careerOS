package com.careeros.domain.resume.repository;

import com.careeros.domain.resume.entity.Resume;

import java.util.List;
import java.util.Optional;

public interface ResumeRepository {
    Resume save(Resume resume);
    Optional<Resume> findById(String id);
    Resume getByIdOrThrow(String id);
    List<Resume> findAllByUserId(Long userId);
    Optional<Resume> findActiveByUserId(Long userId);
    List<Resume> findAllActiveByUserIdExcept(Long userId, String excludeResumeId);
    void deactivateAllByUserIdExcept(Long userId, String excludeResumeId);
    int countByUserId(Long userId);
    void delete(Resume resume);
}
