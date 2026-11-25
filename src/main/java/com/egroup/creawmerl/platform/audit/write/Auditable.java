package com.egroup.creawmerl.platform.audit.write;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a service method that changes rows, so {@link AuditAspect} binds an {@link AuditContext}
 * around it. The rows themselves are recorded by {@link AuditEntityListener}; this annotation only
 * adds what an entity can't know: the request body and, when nobody is signed in, the actor.
 *
 * <pre>{@code
 * @Auditable                                      // args[0] is the input payload
 * @Auditable(payloadIndex = 1)                    // args[1], e.g. update(id, dto)
 * @Auditable(payloadIndex = -1, performedByIndex = 0)  // no payload; args[0] is the acting user's id
 * }</pre>
 *
 * <p>Never point {@code payloadIndex} at credentials: a password, code or token. The payload is
 * stored as sent (nothing is redacted), so a credential must never reach the audit writer.</p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Auditable {

    /** Index of the argument stored as {@code input_payload}; {@code -1} for none. */
    int payloadIndex() default 0;

    /**
     * Index of an {@code Integer} argument holding the acting user's id, for writes made while no
     * one is signed in (a password reset); {@code -1} to use the signed-in user.
     */
    int performedByIndex() default -1;

    /**
     * Index of a {@code String} argument holding the operation name stored as {@code endpoint} in place of the
     * route template, for a write a channel makes on someone's behalf ({@code ussd/session-rating}); {@code -1}
     * to use the route template.
     */
    int endpointIndex() default -1;
}
