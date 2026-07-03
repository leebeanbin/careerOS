package com.careeros.global.aop;

import com.careeros.global.exception.DomainException;
import com.careeros.global.exception.ErrorCode;
import com.careeros.global.lock.DistributedLock;
import com.careeros.global.lock.LockManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
// order 0 < @Transactional's LOWEST_PRECEDENCE — the lock MUST wrap the tx
// (CLAUDE.md rule): otherwise the lock can release before commit and a
// concurrent caller reads pre-commit state. Without @Order both aspects sat
// at LOWEST_PRECEDENCE and the relative order was undefined.
@org.springframework.core.annotation.Order(0)
public class DistributedLockAspect {

    private final LockManager lockManager;

    @Around("@annotation(distributedLock)")
    public Object lock(ProceedingJoinPoint joinPoint, DistributedLock distributedLock) throws Throwable {
        String lockKey = parseSpelKey(
                ((MethodSignature) joinPoint.getSignature()).getParameterNames(),
                joinPoint.getArgs(),
                distributedLock.key()
        );
        String lockValue = UUID.randomUUID().toString();

        boolean acquired = lockManager.acquire(lockKey, lockValue,
                distributedLock.waitTime(), distributedLock.leaseTime());

        if (!acquired) {
            log.warn("Lock acquisition failed - key={} - traceId={}", lockKey, MDC.get("traceId"));
            throw new DomainException(ErrorCode.INTERNAL_SERVER_ERROR, "동시 요청으로 인해 처리에 실패했습니다.");
        }

        try {
            return joinPoint.proceed();
        } finally {
            lockManager.release(lockKey, lockValue);
        }
    }

    private String parseSpelKey(String[] paramNames, Object[] args, String spelExpr) {
        ExpressionParser parser = new SpelExpressionParser();
        StandardEvaluationContext ctx = new StandardEvaluationContext();
        for (int i = 0; i < paramNames.length; i++) ctx.setVariable(paramNames[i], args[i]);
        return parser.parseExpression(spelExpr).getValue(ctx, String.class);
    }
}
