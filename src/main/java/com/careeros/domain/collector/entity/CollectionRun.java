package com.careeros.domain.collector.entity;

import com.careeros.domain.job.entity.JobSource;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Document(collection = "collection_runs")
@CompoundIndex(name = "source_startedAt", def = "{'source': 1, 'startedAt': -1}")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CollectionRun {

    @Id private String id;
    @Indexed private JobSource source;
    private CollectionRunStatus status;
    private int collectedCount;
    private int upsertedCount;
    private int failedCount;
    private List<String> warnings;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;

    public static CollectionRun start(JobSource source) {
        CollectionRun run = new CollectionRun();
        run.id = UUID.randomUUID().toString();
        run.source = source;
        run.status = CollectionRunStatus.RUNNING;
        run.warnings = new ArrayList<>();
        run.startedAt = LocalDateTime.now();
        return run;
    }

    public void complete(int collectedCount, int upsertedCount, int failedCount, List<String> warnings) {
        this.collectedCount = collectedCount;
        this.upsertedCount = upsertedCount;
        this.failedCount = failedCount;
        this.warnings = warnings != null ? warnings : List.of();
        this.status = failedCount > 0 && upsertedCount == 0
                ? CollectionRunStatus.FAILED
                : failedCount > 0 ? CollectionRunStatus.PARTIAL_SUCCESS : CollectionRunStatus.COMPLETED;
        this.completedAt = LocalDateTime.now();
    }

    public void fail(String reason) {
        this.errorMessage = reason;
        this.status = CollectionRunStatus.FAILED;
        this.completedAt = LocalDateTime.now();
    }

    public String runId() { return id; }
}
