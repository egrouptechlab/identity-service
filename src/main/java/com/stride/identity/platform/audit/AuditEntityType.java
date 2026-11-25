package com.stride.identity.platform.audit;

/** Values written to {@code audit_log.entity_type}: the table the audited row belongs to. */
public final class AuditEntityType {

    public static final String ORGANISATION = "organisation";
    public static final String ORGANISATION_USER = "organisation_user";

    private AuditEntityType() {
    }
}
