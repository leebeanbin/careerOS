package com.careeros.domain.github.event;

public record GithubConnectedEvent(Long userId, String profileId, String username) {}
