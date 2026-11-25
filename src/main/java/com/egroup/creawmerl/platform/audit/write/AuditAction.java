package com.egroup.creawmerl.platform.audit.write;

/** The {@code action} values of {@code audit_logs} (portal contract, Audit log). */
public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE,
    DOWNLOAD,
    EXPORT,
    REVEAL;

    /**
     * The action for an update of an existing row, by the contract's rule: {@code DELETE} when the
     * update sets {@code is_deleted}, otherwise {@code UPDATE}. An insert is always {@code CREATE}.
     */
    public static AuditAction forUpdate(final boolean wasDeleted, final boolean nowDeleted) {
        return !wasDeleted && nowDeleted ? DELETE : UPDATE;
    }
}
