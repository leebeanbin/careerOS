package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.entity.AdvisorReport;
import com.careeros.domain.advisor.entity.ReportStatus;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;
import java.util.Optional;

public interface AdvisorReportRepository {
    AdvisorReport save(AdvisorReport report);
    Optional<AdvisorReport> findById(String id);
    Optional<AdvisorReport> findLatestByUserId(Long userId);
    boolean existsByUserIdAndStatus(Long userId, ReportStatus status);
    List<AdvisorReport> findByUserIdCursor(Long userId, String lastId, int limit);
    List<AdvisorReport> findByUserIdPaged(Long userId, int page, int size);
    long countByUserId(Long userId);

    default AdvisorReport getByIdOrThrow(String id) {
        return findById(id).orElseThrow(
                () -> new DomainException(ErrorCode.ADVISOR_REPORT_NOT_FOUND));
    }
}
