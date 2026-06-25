package com.careeros.global.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public class CursorEncoder {

    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static String encode(String lastId, double lastScore) {
        String json = "{\"lastId\":\"" + lastId + "\",\"lastScore\":" + lastScore + ",\"direction\":\"NEXT\"}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    public static String encode(String lastId) {
        String json = "{\"lastId\":\"" + lastId + "\",\"direction\":\"NEXT\"}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    @SneakyThrows
    public static CursorPayload decode(String cursor) {
        byte[] bytes = Base64.getUrlDecoder().decode(cursor);
        return objectMapper.readValue(bytes, CursorPayload.class);
    }

    public static String safeDecodeLastId(String cursor) {
        if (cursor == null || cursor.isBlank()) return null;
        try { return decode(cursor).lastId(); } catch (Exception e) { return null; }
    }

    public record CursorPayload(String lastId, Double lastScore, String direction) {}
}
