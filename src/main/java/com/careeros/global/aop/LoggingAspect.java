package com.careeros.global.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Slf4j
public class LoggingAspect {

    @Around("execution(public * com.careeros.domain.*.service..*ServiceImpl.*(..))")
    public Object logExecution(ProceedingJoinPoint joinPoint) throws Throwable {
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = joinPoint.getSignature().getName();
        int argCount = joinPoint.getArgs().length;

        log.debug("[ENTER] {}.{}() - args:{} - traceId={}", className, methodName, argCount, traceId());

        long start = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            long ms = System.currentTimeMillis() - start;
            log.debug("[EXIT] {}.{}() - {}ms - traceId={}", className, methodName, ms, traceId());
            return result;
        } catch (Throwable t) {
            long ms = System.currentTimeMillis() - start;
            log.error("[ERROR] {}.{}() - {}ms - {} - traceId={}",
                    className, methodName, ms, t.getClass().getSimpleName(), traceId(), t);
            throw t;
        }
    }

    private String traceId() {
        String id = MDC.get("traceId");
        return id != null ? id : "unknown";
    }
}
