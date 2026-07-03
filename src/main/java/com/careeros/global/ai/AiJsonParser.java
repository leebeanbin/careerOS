package com.careeros.global.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Output parser for LLM responses. Local/small models decorate their JSON in
 * predictable ways — reasoning blocks, markdown fences, surrounding prose,
 * trailing commas — all of which are stripped here so every provider and
 * model funnels through one normalization point.
 */
@Component
public class AiJsonParser {

    // qwen3-family models emit <think>...</think> before the answer by default
    private static final Pattern THINK_BLOCK =
            Pattern.compile("(?s)<think(?:ing)?>.*?</think(?:ing)?>\\s*");

    private final ObjectMapper mapper;

    public AiJsonParser(ObjectMapper objectMapper) {
        this.mapper = objectMapper.copy()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                // small models occasionally emit trailing commas — repairable, not fatal
                .enable(JsonReadFeature.ALLOW_TRAILING_COMMA.mappedFeature());
    }

    public <T> T parse(String json, Class<T> type) {
        String cleaned = normalizeModelOutput(json);
        try {
            return mapper.readValue(cleaned, type);
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, "JSON_PARSE",
                    "AI 응답을 JSON으로 파싱할 수 없습니다: " + e.getOriginalMessage());
        }
    }

    public List<String> parseList(String json) {
        String cleaned = normalizeModelOutput(json);
        try {
            return mapper.readValue(cleaned, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            throw new AiCallException(AiFailureType.INVALID_JSON, "JSON_PARSE",
                    "AI 응답을 JSON 배열로 파싱할 수 없습니다: " + e.getOriginalMessage());
        }
    }

    /**
     * Normalization pipeline, in order:
     * 1. drop reasoning blocks   2. unwrap markdown fences
     * 3. if what remains still isn't bare JSON, extract the first balanced
     *    JSON value from surrounding prose ("Sure! Here's the JSON: {...}").
     * Public so raw-JSON validators normalize exactly the way parse() does.
     */
    public String normalizeModelOutput(String raw) {
        if (raw == null) return "{}";
        String s = THINK_BLOCK.matcher(raw).replaceAll("").trim();
        s = stripMarkdownCodeBlock(s);
        if (s.startsWith("{") || s.startsWith("[")) return s;
        String extracted = extractBalancedJson(s);
        return extracted != null ? extracted : s;
    }

    private String stripMarkdownCodeBlock(String trimmed) {
        if (trimmed.startsWith("```")) {
            int newline = trimmed.indexOf('\n');
            int closing = trimmed.lastIndexOf("```");
            if (newline >= 0 && closing > newline) {
                return trimmed.substring(newline + 1, closing).trim();
            }
        }
        return trimmed;
    }

    /** First balanced {...} or [...] in the text, string-aware so braces inside values don't miscount. */
    private String extractBalancedJson(String text) {
        int start = -1;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{' || c == '[') { start = i; break; }
        }
        if (start < 0) return null;

        char open = text.charAt(start);
        char close = open == '{' ? '}' : ']';
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (escaped) { escaped = false; continue; }
            if (c == '\\') { escaped = true; continue; }
            if (c == '"') { inString = !inString; continue; }
            if (inString) continue;
            if (c == open) depth++;
            else if (c == close && --depth == 0) {
                return text.substring(start, i + 1);
            }
        }
        return null;
    }
}
