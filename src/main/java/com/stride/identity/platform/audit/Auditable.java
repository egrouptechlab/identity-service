package com.stride.identity.platform.audit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a service method that changes rows, so {@link AuditAspect} binds an {@link AuditContext}
 * around it — the actor to record when the method runs with no signed-in session (foundation part
 * 6 isn't built yet; once it is, a missing override falls back to the session instead of
 * {@code null}).
 *
 * <pre>{@code
 * @Auditable(performedByIndex = 0)  // args[0] is the acting user's user_account_id
 * }</pre>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Auditable {

    /** Index of a {@code Long} argument holding the acting user's {@code user_account_id}; {@code -1} for none. */
    int performedByIndex() default -1;
}
