package com.careeros.global.ai.harness.token;

import com.careeros.global.ai.harness.HarnessProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class TokenBudgetManager {

    private final HarnessProperties harnessProperties;
    private final SmartTruncationStrategy truncationStrategy;

    public String applyBudget(String text, String stepName) {
        int maxChars = harnessProperties.budgetFor(stepName);
        return truncationStrategy.truncate(text, maxChars);
    }

    public int budgetFor(String stepName) {
        return harnessProperties.budgetFor(stepName);
    }
}
