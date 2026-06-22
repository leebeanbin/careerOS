package com.careeros.domain.github.event;

public record GithubSyncedEvent(String syncId, Long userId, int analyzedCount) {}
