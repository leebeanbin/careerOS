package com.careeros.global.common;

public record CursorRequest(
        String cursor,
        int size
) {
    public static CursorRequest of(String cursor, Integer size) {
        return new CursorRequest(cursor, size != null ? size : 20);
    }

    public boolean hasNext() {
        return cursor != null && !cursor.isBlank();
    }
}
