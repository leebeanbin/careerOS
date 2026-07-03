package com.careeros.global.common;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EnumUtils {

    public static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) return fallback;
        // small models emit "Backend Engineer"/"backend-engineer" — normalize separators too
        String normalized = value.trim().toUpperCase().replaceAll("[\\s-]+", "_");
        try { return Enum.valueOf(type, normalized); } catch (IllegalArgumentException e) {
            log.warn("Unknown enum value '{}' for {}, using fallback {}", value, type.getSimpleName(), fallback);
            return fallback;
        }
    }
}
