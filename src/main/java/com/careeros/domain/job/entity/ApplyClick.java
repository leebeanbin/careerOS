package com.careeros.domain.job.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "apply_clicks")
@CompoundIndex(name = "userId_jobId", def = "{'userId': 1, 'jobId': 1}")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApplyClick {

    @Id private String id;
    private Long userId;
    private String jobId;
    private String applyUrl;
    private LocalDateTime clickedAt;

    public static ApplyClick of(Long userId, String jobId, String applyUrl) {
        ApplyClick click = new ApplyClick();
        click.userId = userId;
        click.jobId = jobId;
        click.applyUrl = applyUrl;
        click.clickedAt = LocalDateTime.now();
        return click;
    }
}
