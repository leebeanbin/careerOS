package com.careeros.global.ai;

import com.careeros.domain.audit.entity.AiCallHistory;
import com.careeros.domain.audit.service.AuditService;
import com.careeros.domain.resume.entity.ResumeAnalysisResult;
import com.careeros.domain.resume.service.ResumeAnalysisValidator;
import com.careeros.global.exception.DomainException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AiStructuredExtractorImplTest {

    @Mock AiClient aiClient;
    @Mock AuditService auditService;
    @Mock ResumeAnalysisValidator resumeValidator;

    private AiStructuredExtractorImpl extractor;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        AiJsonParser aiJsonParser = new AiJsonParser(mapper);
        AiFallbackPolicy fallbackPolicy = new AiFallbackPolicy();
        AiProviderProperties props = new AiProviderProperties();
        props.setMaxRetries(1);
        props.getModel().setExtraction("gpt-4o-mini");
        extractor = new AiStructuredExtractorImpl(aiClient, aiJsonParser, fallbackPolicy, auditService, props, resumeValidator);
    }

    @Test
    void analyzeResume_validJson_returnsResult() {
        String validJson = """
                {
                  "extractedSkillNames": ["Java", "Spring Boot"],
                  "workExperiences": [
                    {"companyName": "Tech Co", "title": "Backend Dev", "startDate": "2022-01", "endDate": "present", "skills": ["Java"]}
                  ],
                  "educations": [],
                  "projects": [],
                  "warnings": []
                }
                """;
        when(aiClient.call(any(), any(), any(), any()))
                .thenReturn(new AiClient.AiClientResponse(validJson, 150));

        ResumeAnalysisResult result = extractor.analyzeResume("resume text");

        assertThat(result.getExtractedSkillNames()).containsExactly("Java", "Spring Boot");
        assertThat(result.getWorkExperiences()).hasSize(1);
        assertThat(result.getWorkExperiences().get(0).companyName()).isEqualTo("Tech Co");
    }

    @Test
    void analyzeResume_markdownWrappedJson_stripsAndParses() {
        String wrappedJson = """
                ```json
                {"extractedSkillNames": ["Python"], "workExperiences": [], "educations": [], "projects": [], "warnings": []}
                ```""";
        when(aiClient.call(any(), any(), any(), any()))
                .thenReturn(new AiClient.AiClientResponse(wrappedJson, 80));

        ResumeAnalysisResult result = extractor.analyzeResume("text");

        assertThat(result.getExtractedSkillNames()).containsExactly("Python");
    }

    @Test
    void analyzeResume_invalidJsonThenValid_retriesAndSucceeds() {
        String validJson = """
                {"extractedSkillNames": ["Go"], "workExperiences": [], "educations": [], "projects": [], "warnings": []}
                """;
        when(aiClient.call(any(), any(), any(), any()))
                .thenReturn(new AiClient.AiClientResponse("not valid json !!!", 10))
                .thenReturn(new AiClient.AiClientResponse(validJson, 90));

        ResumeAnalysisResult result = extractor.analyzeResume("text");

        assertThat(result.getExtractedSkillNames()).containsExactly("Go");
        verify(aiClient, times(2)).call(any(), any(), any(), any());
    }

    @Test
    void analyzeResume_allRetriesExhausted_throwsDomainException() {
        when(aiClient.call(any(), any(), any(), any()))
                .thenThrow(new AiCallException(AiFailureType.PROVIDER_ERROR, "RESUME_ANALYSIS", "Provider down"));

        assertThatThrownBy(() -> extractor.analyzeResume("text"))
                .isInstanceOf(DomainException.class);
    }

    @Test
    void analyzeResume_success_recordsAuditHistory() {
        String validJson = """
                {"extractedSkillNames": ["Kotlin"], "workExperiences": [], "educations": [], "projects": [], "warnings": []}
                """;
        when(aiClient.call(any(), any(), any(), any()))
                .thenReturn(new AiClient.AiClientResponse(validJson, 200));

        extractor.analyzeResume("text");

        ArgumentCaptor<AiCallHistory> captor = ArgumentCaptor.forClass(AiCallHistory.class);
        verify(auditService).recordAiCall(captor.capture());
        assertThat(captor.getValue().isSuccess()).isTrue();
        assertThat(captor.getValue().getTokensUsed()).isEqualTo(200);
    }

    @Test
    void analyzeResume_failure_recordsFailureHistory() {
        when(aiClient.call(any(), any(), any(), any()))
                .thenThrow(new AiCallException(AiFailureType.TIMEOUT, "RESUME_ANALYSIS", "Timed out"));

        assertThatThrownBy(() -> extractor.analyzeResume("text")).isInstanceOf(DomainException.class);

        ArgumentCaptor<AiCallHistory> captor = ArgumentCaptor.forClass(AiCallHistory.class);
        verify(auditService, atLeastOnce()).recordAiCall(captor.capture());
        assertThat(captor.getAllValues().stream().anyMatch(h -> !h.isSuccess())).isTrue();
    }
}
