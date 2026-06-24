package com.careeros.domain.candidate.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.List;

@Document(collection = "candidate_preferences")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidatePreference {

    @Id
    private String id;

    @Indexed(unique = true)
    private Long userId;

    private List<String> countries;
    private List<String> employmentTypes;
    private List<String> remoteTypes;
    private List<String> roleCategories;
    private LocalDateTime updatedAt;

    public static CandidatePreference defaultPreference(Long userId) {
        CandidatePreference p = new CandidatePreference();
        p.userId = userId;
        p.countries = List.of();
        p.employmentTypes = List.of();
        p.remoteTypes = List.of();
        p.roleCategories = List.of();
        p.updatedAt = LocalDateTime.now();
        return p;
    }

    public void assertOwnership(Long userId) {
        if (!this.userId.equals(userId)) throw new DomainException(ErrorCode.FORBIDDEN);
    }

    public void update(List<String> countries, List<String> employmentTypes,
                       List<String> remoteTypes, List<String> roleCategories) {
        this.countries = countries != null ? countries : List.of();
        this.employmentTypes = employmentTypes != null ? employmentTypes : List.of();
        this.remoteTypes = remoteTypes != null ? remoteTypes : List.of();
        this.roleCategories = roleCategories != null ? roleCategories : List.of();
        this.updatedAt = LocalDateTime.now();
    }
}
