package com.egroup.creawmerl.shared.security;

import java.util.Optional;

/** What a request does, taken from its HTTP method: the second half of every permission code. */
public enum CrudAction {
    READ, WRITE, UPDATE, DELETE;

    /** GET and HEAD read, POST writes, PUT and PATCH update, DELETE deletes; any other method has no action. */
    public static Optional<CrudAction> of(final String httpMethod) {
        return Optional.ofNullable(switch (httpMethod) {
            case "GET", "HEAD" -> READ;
            case "POST" -> WRITE;
            case "PUT", "PATCH" -> UPDATE;
            case "DELETE" -> DELETE;
            default -> null;
        });
    }
}
