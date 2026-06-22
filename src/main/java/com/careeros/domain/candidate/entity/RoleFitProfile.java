package com.careeros.domain.candidate.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RoleFitProfile {

    private String roleCategory;
    private double fitScore;  // 0.0 – 1.0

    public static RoleFitProfile of(String roleCategory, double fitScore) {
        RoleFitProfile r = new RoleFitProfile();
        r.roleCategory = roleCategory;
        r.fitScore = fitScore;
        return r;
    }
}
