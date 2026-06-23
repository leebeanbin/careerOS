package com.careeros.global.aop;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class LoggingAspectTest {

    LoggingAspect aspect = new LoggingAspect();
    ListAppender<ILoggingEvent> logAppender;
    Logger aspectLogger;

    @BeforeEach
    void setUp() {
        aspectLogger = (Logger) LoggerFactory.getLogger(LoggingAspect.class);
        logAppender = new ListAppender<>();
        logAppender.start();
        aspectLogger.addAppender(logAppender);
    }

    @AfterEach
    void tearDown() {
        aspectLogger.detachAppender(logAppender);
        MDC.clear();
    }

    private ProceedingJoinPoint mockJoinPoint(Object... args) throws Throwable {
        ProceedingJoinPoint jp = mock(ProceedingJoinPoint.class);
        Signature sig = mock(Signature.class);
        when(sig.getName()).thenReturn("someMethod");
        when(jp.getSignature()).thenReturn(sig);
        when(jp.getTarget()).thenReturn(new Object());
        when(jp.getArgs()).thenReturn(args);
        when(jp.proceed()).thenReturn(null);
        return jp;
    }

    @Test
    void logExecution_logsArgCount_notValues() throws Throwable {
        ProceedingJoinPoint jp = mockJoinPoint("secret-password", "user@example.com", "Bearer token123");

        aspect.logExecution(jp);

        List<String> logMessages = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();

        assertThat(logMessages).anyMatch(m -> m.contains("args:3"));
        assertThat(logMessages).noneMatch(m -> m.contains("secret-password"));
        assertThat(logMessages).noneMatch(m -> m.contains("user@example.com"));
        assertThat(logMessages).noneMatch(m -> m.contains("Bearer token123"));
    }

    @Test
    void logExecution_readsTraceIdFromMDC() throws Throwable {
        MDC.put("traceId", "trace-abc123");
        ProceedingJoinPoint jp = mockJoinPoint();

        aspect.logExecution(jp);

        List<String> messages = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(messages).anyMatch(m -> m.contains("trace-abc123"));
    }

    @Test
    void logExecution_noMDC_usesUnknownFallback() throws Throwable {
        ProceedingJoinPoint jp = mockJoinPoint();

        aspect.logExecution(jp);

        List<String> messages = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(messages).anyMatch(m -> m.contains("traceId=unknown"));
    }

    @Test
    void logExecution_onException_logsErrorAndRethrows() throws Throwable {
        ProceedingJoinPoint jp = mockJoinPoint("arg1");
        RuntimeException ex = new RuntimeException("test-error");
        when(jp.proceed()).thenThrow(ex);

        assertThatThrownBy(() -> aspect.logExecution(jp))
                .isSameAs(ex);

        List<String> messages = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(messages).anyMatch(m -> m.contains("[ERROR]"));
        assertThat(messages).anyMatch(m -> m.contains("RuntimeException"));
        // sensitive args still not logged on error
        assertThat(messages).noneMatch(m -> m.contains("arg1"));
    }

    @Test
    void logExecution_sensitiveFieldValues_neverAppearInLog() throws Throwable {
        String fakePassword = "myS3cretP@ssword";
        String fakeToken = "ghp_abcdef123456token";
        String fakeEncryptedToken = "AES256EncryptedPayload==";
        String fakeResumeText = "John Doe\nWork Experience: ...\nSkills: Java, Spring";
        ProceedingJoinPoint jp = mockJoinPoint(fakePassword, fakeToken, fakeEncryptedToken, fakeResumeText);

        aspect.logExecution(jp);

        List<String> messages = logAppender.list.stream()
                .map(ILoggingEvent::getFormattedMessage)
                .toList();
        assertThat(messages).noneMatch(m -> m.contains(fakePassword));
        assertThat(messages).noneMatch(m -> m.contains(fakeToken));
        assertThat(messages).noneMatch(m -> m.contains(fakeEncryptedToken));
        assertThat(messages).noneMatch(m -> m.contains(fakeResumeText));
        assertThat(messages).anyMatch(m -> m.contains("args:4"));
    }
}
