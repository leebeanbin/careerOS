package com.careeros.global.ai.harness.token;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

@Component
@Primary
public class SmartTruncationStrategy implements TextTruncationStrategy {

    private static final String ELLIPSIS = "\n[...중략...]\n";
    private static final double FRONT_RATIO = 0.70;

    @Override
    public String truncate(String text, int maxChars) {
        if (text == null || text.length() <= maxChars) return text;

        int ellipsisLen = ELLIPSIS.length();
        int available = maxChars - ellipsisLen;
        if (available <= 0) return text.substring(0, maxChars);

        int frontChars = (int) (available * FRONT_RATIO);
        int backChars = available - frontChars;

        String front = text.substring(0, frontChars);
        String back = text.substring(text.length() - backChars);
        return front + ELLIPSIS + back;
    }
}
