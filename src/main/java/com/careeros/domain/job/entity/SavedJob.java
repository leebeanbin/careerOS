package com.careeros.domain.job.entity;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "saved_jobs")
@CompoundIndexes({
    @CompoundIndex(name = "userId_jobId", def = "{'userId': 1, 'jobId': 1}", unique = true),
    @CompoundIndex(name = "userId_savedAt", def = "{'userId': 1, 'savedAt': -1}")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavedJob {

    @Id private String id;
    private Long userId;
    private String jobId;
    private LocalDateTime savedAt;

    public static SavedJob of(Long userId, String jobId) {
        SavedJob s = new SavedJob();
        s.userId = userId;
        s.jobId = jobId;
        s.savedAt = LocalDateTime.now();
        return s;
    }
}
