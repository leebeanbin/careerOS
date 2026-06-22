package com.careeros.domain.github.event;

public record GithubSyncStartedEvent(String syncId, Long userId) {}
