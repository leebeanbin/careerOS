package com.careeros.global.ai.harness.token;

import com.careeros.global.ai.harness.HarnessProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenBudgetManagerTest {

    @Mock HarnessProperties harnessProperties;
    @InjectMocks TokenBudgetManager tokenBudgetManager;

    private final SmartTruncationStrategy truncationStrategy = new SmartTruncationStrategy();

    @Test
    void applyBudget_textWithinLimit_returnsUnchanged() {
        when(harnessProperties.budgetFor("resume-extraction")).thenReturn(8000);
        TokenBudgetManager manager = new TokenBudgetManager(harnessProperties, truncationStrategy);
        String text = "a".repeat(5000);

        String result = manager.applyBudget(text, "resume-extraction");

        assertThat(result).isEqualTo(text);
    }

    @Test
    void applyBudget_textExceedsLimit_truncatesWithEllipsis() {
        when(harnessProperties.budgetFor("resume-extraction")).thenReturn(8000);
        TokenBudgetManager manager = new TokenBudgetManager(harnessProperties, truncationStrategy);
        String text = "a".repeat(20000);

        String result = manager.applyBudget(text, "resume-extraction");

        assertThat(result.length()).isLessThanOrEqualTo(8000);
        assertThat(result).contains("[...중략...]");
    }

    @Test
    void smartTruncation_preservesFrontAndBack() {
        int max = 100;
        String text = "A".repeat(200);
        SmartTruncationStrategy strategy = new SmartTruncationStrategy();

        String result = strategy.truncate(text, max);

        assertThat(result.length()).isLessThanOrEqualTo(max);
        assertThat(result).startsWith("A");
        assertThat(result).endsWith("A");
    }
}
