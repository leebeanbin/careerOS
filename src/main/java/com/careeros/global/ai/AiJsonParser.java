package com.careeros.global.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AiJsonParser {

    private final ObjectMapper mapper;

    public AiJsonParser(ObjectMapper objectMapper) {
        this.mapper = objectMapper.copy()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public <T> T parse(String json, Class<T> type) {
        String cleaned = stripMarkdownCodeBlock(json);
        try {
            return mapper.readValue(cleaned, type);
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, "JSON_PARSE",
                    "AI 응답을 JSON으로 파싱할 수 없습니다: " + e.getOriginalMessage());
        }
    }

    public List<String> parseList(String json) {
        String cleaned = stripMarkdownCodeBlock(json);
        try {
            return mapper.readValue(cleaned, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, "JSON_PARSE",
                    "AI 응답을 JSON 배열로 파싱할 수 없습니다: " + e.getOriginalMessage());
        }
    }

    /** Public so raw-JSON validators can normalize fenced output the same way parse() does. */
    public String stripMarkdownCodeBlock(String json) {
        if (json == null) return "{}";
        String trimmed = json.trim();
        if (trimmed.startsWith("```")) {
            int newline = trimmed.indexOf('\n');
            int closing = trimmed.lastIndexOf("```");
            if (newline >= 0 && closing > newline) {
                return trimmed.substring(newline + 1, closing).trim();
            }
        }
        return trimmed;
    }
}
