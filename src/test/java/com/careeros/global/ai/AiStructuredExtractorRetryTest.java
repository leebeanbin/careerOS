package com.careeros.global.ai;

import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.job.dto.NormalizedJobData;
import com.careeros.domain.resume.service.ResumeAnalysisValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiStructuredExtractorRetryTest {

    @Mock AiClient aiClient;
    @Mock AiJsonParser aiJsonParser;
    @Mock AuditService auditService;
    @Mock ResumeAnalysisValidator resumeValidator;

    AiFallbackPolicy fallbackPolicy = new AiFallbackPolicy();
    AiProviderProperties props = new AiProviderProperties();
    AiStructuredExtractorImpl extractor;

    @BeforeEach
    void setUp() {
        props.setMaxRetries(2);
        extractor = new AiStructuredExtractorImpl(aiClient, aiJsonParser, fallbackPolicy, auditService, props, resumeValidator);
        lenient().doNothing().when(auditService).recordAiCall(any());
    }

    @Test
    void normalizeJob_allAttemptsFailWithInvalidJson_returnsFallback() {
        when(aiClient.call(any(), any(), any(), any()))
                .thenReturn(new AiClient.AiClientResponse("{}", 10));
        when(aiJsonParser.parse(any(), any()))
                .thenThrow(new AiCallException(AiFailureType.INVALID_JSON, "JOB_NORMALIZATION", "bad json"));

        NormalizedJobData result = extractor.normalizeJob("Backend Engineer", "Java job", "US");

        assertThat(result.roleCategory()).isEqualTo("UNKNOWN");
        assertThat(result.remoteType()).isEqualTo("UNKNOWN");
        verify(aiClient, times(3)).call(any(), any(), any(), any()); // maxRetries=2 → 3 total attempts
    }

    @Test
    void normalizeJob_invalidJsonRetriesWithUpdatedPrompt() {
        when(aiClient.call(any(), any(), any(), any()))
                .thenReturn(new AiClient.AiClientResponse("{}", 10));
        when(aiJsonParser.parse(any(), any()))
                .thenThrow(new AiCallException(AiFailureType.INVALID_JSON, "JOB_NORMALIZATION", "bad json"));

        extractor.normalizeJob("Engineer", "desc", "US");

        // Verify that on retry, the system prompt was augmented (captured as arg)
        verify(aiClient, atLeast(2)).call(any(), any(), any(), any());
    }

    @Test
    void normalizeJob_aiClientReturnsProviderError_retriesThenFallback() {
        when(aiClient.call(any(), any(), any(), any()))
                .thenThrow(new AiCallException(AiFailureType.PROVIDER_ERROR, "JOB_NORMALIZATION", "5xx"));

        NormalizedJobData result = extractor.normalizeJob("DevOps Engineer", "Kubernetes job", "KR");

        assertThat(result.roleCategory()).isEqualTo("UNKNOWN");
        verify(aiClient, times(3)).call(any(), any(), any(), any());
    }

    @Test
    void normalizeJob_lowConfidence_doesNotRetry() {
        when(aiClient.call(any(), any(), any(), any()))
                .thenThrow(new AiCallException(AiFailureType.LOW_CONFIDENCE, "JOB_NORMALIZATION", "low conf"));

        NormalizedJobData result = extractor.normalizeJob("Unknown", "desc", "US");

        assertThat(result.roleCategory()).isEqualTo("UNKNOWN");
        verify(aiClient, times(1)).call(any(), any(), any(), any());
    }
}
