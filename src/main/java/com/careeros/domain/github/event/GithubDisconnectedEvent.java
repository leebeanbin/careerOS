package com.careeros.domain.github.event;

public record GithubDisconnectedEvent(Long userId, String profileId) {}
