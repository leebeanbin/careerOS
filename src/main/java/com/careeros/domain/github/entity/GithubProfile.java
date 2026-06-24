package com.careeros.domain.github.entity;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "github_profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GithubProfile {

    @Id private String id;
    @Indexed(unique = true) private Long userId;
    private String username;
    private String encryptedToken;
    private boolean connectedByOAuth;
    private LocalDateTime connectedAt;
    private LocalDateTime lastSyncedAt;

    public static GithubProfile createOAuth(Long userId, String username, String encryptedToken) {
        GithubProfile p = new GithubProfile();
        p.userId = userId;
        p.username = username;
        p.encryptedToken = encryptedToken;
        p.connectedByOAuth = true;
        p.connectedAt = LocalDateTime.now();
        return p;
    }

    public static GithubProfile createPublic(Long userId, String username) {
        GithubProfile p = new GithubProfile();
        p.userId = userId;
        p.username = username;
        p.connectedByOAuth = false;
        p.connectedAt = LocalDateTime.now();
        return p;
    }

    public void assertOwnership(Long userId) {
        if (!this.userId.equals(userId)) throw new DomainException(ErrorCode.FORBIDDEN);
    }

    public void reconnectOAuth(String username, String encryptedToken) {
        this.username = username;
        this.encryptedToken = encryptedToken;
        this.connectedByOAuth = true;
        this.connectedAt = LocalDateTime.now();
    }

    public void disconnect() {
        this.encryptedToken = null;
    }

    public void markSynced() {
        this.lastSyncedAt = LocalDateTime.now();
    }

    public boolean hasOAuthToken() {
        return encryptedToken != null;
    }
}
