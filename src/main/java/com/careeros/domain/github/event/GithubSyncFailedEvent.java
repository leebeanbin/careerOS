package com.careeros.domain.github.event;

public record GithubSyncFailedEvent(String syncId, Long userId, String reason) {}
