package com.careeros.global.ai.harness.token;

public interface TextTruncationStrategy {
    String truncate(String text, int maxChars);
}
