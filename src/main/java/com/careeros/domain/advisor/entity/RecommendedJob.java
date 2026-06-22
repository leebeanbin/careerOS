package com.careeros.domain.advisor.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecommendedJob {

    private String jobId;
    private String title;
    private String companyName;
    private double score;
    private String applyUrl;
    private String narrative;

    public static RecommendedJob of(String jobId, String title, String companyName,
                                     double score, String applyUrl, String narrative) {
        RecommendedJob r = new RecommendedJob();
        r.jobId = jobId;
        r.title = title;
        r.companyName = companyName;
        r.score = score;
        r.applyUrl = applyUrl;
        r.narrative = narrative;
        return r;
    }
}
