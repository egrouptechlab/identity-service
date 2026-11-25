package com.egroup.creawmerl.platform.audit.write;

/**
 * The {@code source} values of {@code audit_logs}, as the portal contract and the table's CHECK
 * constraint define them. This service writes only {@code HTTP}; {@code KAFKA} is kept so older
 * rows still read.
 */
public enum AuditSource {
    HTTP,
    KAFKA
}
