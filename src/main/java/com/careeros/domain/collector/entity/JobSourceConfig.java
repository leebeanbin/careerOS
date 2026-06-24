package com.careeros.domain.collector.entity;

import com.careeros.domain.job.entity.JobSource;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "job_source_configs")
@CompoundIndex(name = "source_token", def = "{'source': 1, 'boardToken': 1}", unique = true)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobSourceConfig {

    @Id private String id;
    private JobSource source;
    private String companyName;
    private String boardToken;
    @Indexed
    private boolean enabled;
    private String countryHint;

    public static JobSourceConfig of(JobSource source, String companyName,
                                    String boardToken, String countryHint) {
        JobSourceConfig c = new JobSourceConfig();
        c.source = source;
        c.companyName = companyName;
        c.boardToken = boardToken;
        c.countryHint = countryHint;
        c.enabled = true;
        return c;
    }
}
