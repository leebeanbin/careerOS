package com.careeros.domain.digest.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Document(collection = "job_digest_records")
@CompoundIndex(name = "jobId_digestDate_uniq", def = "{'jobId': 1, 'digestDate': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobDigestRecord {

    @Id
    private String id;
    private String jobId;
    private LocalDate digestDate;
    private LocalDateTime createdAt;

    public static JobDigestRecord of(String jobId, LocalDate digestDate) {
        JobDigestRecord r = new JobDigestRecord();
        r.jobId = jobId;
        r.digestDate = digestDate;
        r.createdAt = LocalDateTime.now();
        return r;
    }
}
