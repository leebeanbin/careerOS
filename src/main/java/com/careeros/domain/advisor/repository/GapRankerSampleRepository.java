package com.careeros.domain.advisor.repository;

import com.careeros.domain.advisor.entity.GapRankerSample;
import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;

import java.util.List;

public interface GapRankerSampleRepository {
    GapRankerSample save(GapRankerSample sample);
    List<GapRankerSample> findAllByUserId(Long userId);

    default GapRankerSample getByIdOrThrow(String id) {
        throw new DomainException(ErrorCode.RESOURCE_NOT_FOUND, "GapRanker sample not found");
    }
}
