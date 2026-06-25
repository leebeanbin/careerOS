package com.careeros.global.common;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EnumUtils {

    public static <E extends Enum<E>> E parse(Class<E> type, String value, E fallback) {
        if (value == null || value.isBlank()) return fallback;
        try { return Enum.valueOf(type, value.toUpperCase()); } catch (IllegalArgumentException e) {
            log.warn("Unknown enum value '{}' for {}, using fallback {}", value, type.getSimpleName(), fallback);
            return fallback;
        }
    }
}
