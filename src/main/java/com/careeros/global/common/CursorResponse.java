package com.careeros.global.common;

import java.util.List;
import java.util.function.Function;

public record CursorResponse<T>(
        List<T> items,
        String nextCursor,
        boolean hasNext
) {
    public static <T> CursorResponse<T> of(List<T> items, String nextCursor) {
        return new CursorResponse<>(items, nextCursor, nextCursor != null);
    }

    public static <T> CursorResponse<T> empty() {
        return new CursorResponse<>(List.of(), null, false);
    }

    public static <E, D> CursorResponse<D> paginate(
            List<E> fetched, int size,
            Function<E, String> cursorFn,
            Function<E, D> mapper) {
        boolean hasNext = fetched.size() > size;
        List<E> page = hasNext ? fetched.subList(0, size) : fetched;
        String nextCursor = hasNext ? cursorFn.apply(page.get(page.size() - 1)) : null;
        return new CursorResponse<>(page.stream().map(mapper).toList(), nextCursor, hasNext);
    }
}
