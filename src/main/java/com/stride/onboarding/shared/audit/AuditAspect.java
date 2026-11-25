package com.stride.onboarding.shared.audit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Binds an {@link AuditContext} around every {@link Auditable} method.
 *
 * <p>Ordered first, so it wraps the {@code @Transactional} proxy: a row flushed at commit still
 * sees the context. A nested {@code @Auditable} call keeps the outer context.</p>
 */
// Named explicitly: com.egroup.creawmerl has its own AuditAspect, scanned into the same context
// until foundation part 8 removes it, and bean ids collide on the unqualified class name otherwise.
@Aspect
@Component("onboardingAuditAspect")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuditAspect {

    @Around("@annotation(com.stride.onboarding.shared.audit.Auditable)")
    public Object bindContext(final ProceedingJoinPoint call) throws Throwable {
        if (AuditContext.CURRENT.isBound()) {
            return call.proceed();
        }
        Auditable auditable = ((MethodSignature) call.getSignature()).getMethod().getAnnotation(Auditable.class);
        Long performedBy = argumentAt(call.getArgs(), auditable.performedByIndex());
        return ScopedValue.where(AuditContext.CURRENT, new AuditContext(performedBy)).call(call::proceed);
    }

    private static Long argumentAt(final Object[] args, final int index) {
        return index >= 0 && index < args.length && args[index] instanceof Long value ? value : null;
    }
}
