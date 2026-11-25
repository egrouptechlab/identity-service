package com.egroup.creawmerl.platform.audit.write;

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
 * <p>Ordered first, so it wraps the {@code @Transactional} proxy: rows flushed at commit still see
 * the context. A nested {@code @Auditable} call keeps the outer context, so the payload is the one
 * the request came in with.</p>
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuditAspect {

    /** Binds the context for the call, unless an outer {@code @Auditable} call already did. */
    @Around("@annotation(com.egroup.creawmerl.platform.audit.write.Auditable)")
    public Object bindContext(final ProceedingJoinPoint call) throws Throwable {
        if (AuditContext.CURRENT.isBound()) {
            return call.proceed();
        }
        Auditable auditable = ((MethodSignature) call.getSignature()).getMethod().getAnnotation(Auditable.class);
        Object[] args = call.getArgs();
        AuditContext context = new AuditContext(
                argumentAt(args, auditable.payloadIndex()),
                (Integer) argumentAt(args, auditable.performedByIndex()),
                (String) argumentAt(args, auditable.endpointIndex()));
        return ScopedValue.where(AuditContext.CURRENT, context).call(call::proceed);
    }

    private static Object argumentAt(final Object[] args, final int index) {
        return index >= 0 && index < args.length ? args[index] : null;
    }
}
