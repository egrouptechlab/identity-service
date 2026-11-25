package com.egroup.creawmerl.shared.security;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.shared.security.PermissionArea.AUDIT;
import static com.egroup.creawmerl.shared.security.PermissionArea.CHANNEL;
import static com.egroup.creawmerl.shared.security.PermissionArea.ACCESS;
import static com.egroup.creawmerl.shared.security.PermissionArea.FEEDBACK;
import static com.egroup.creawmerl.shared.security.PermissionArea.PARTICIPANT;
import static com.egroup.creawmerl.shared.security.PermissionArea.RECORD;
import static com.egroup.creawmerl.shared.security.PermissionArea.MASTER_DATA;
import static com.egroup.creawmerl.shared.security.PermissionArea.REPORT;
import static com.egroup.creawmerl.shared.security.PermissionArea.USER;
import static com.egroup.creawmerl.shared.security.PermissionArea.WORKFLOW;

/**
 * The permission catalogue: every code the service checks. The {@code permission} table holds the
 * same codes (the pillar-scoped and 2026-10-30 canonical-role SQL seeds).
 */
public enum PermissionCode {
    PARTICIPANT_READ(PARTICIPANT), PARTICIPANT_WRITE(PARTICIPANT), PARTICIPANT_UPDATE(PARTICIPANT), PARTICIPANT_DELETE(PARTICIPANT),
    RECORD_READ(RECORD), RECORD_WRITE(RECORD), RECORD_UPDATE(RECORD), RECORD_DELETE(RECORD),
    REPORT_READ(REPORT), REPORT_WRITE(REPORT), REPORT_UPDATE(REPORT), REPORT_DELETE(REPORT),
    USER_READ(USER), USER_WRITE(USER), USER_UPDATE(USER), USER_DELETE(USER),
    MASTER_DATA_WRITE(MASTER_DATA), MASTER_DATA_UPDATE(MASTER_DATA), MASTER_DATA_DELETE(MASTER_DATA),
    AUDIT_READ(AUDIT),
    ACCESS_MANAGE(ACCESS),
    FEEDBACK_READ(FEEDBACK), FEEDBACK_UPDATE(FEEDBACK),
    CHANNEL_READ(CHANNEL), CHANNEL_WRITE(CHANNEL),
    GRANT_PREPARE(WORKFLOW), GRANT_REVIEW(WORKFLOW), GRANT_APPROVE(WORKFLOW), GRADUATION_APPROVE(WORKFLOW), GROUP_APPROVE(WORKFLOW),
    FIELD_SUBMISSION_REVIEW(WORKFLOW), DOCUMENT_VERIFY(WORKFLOW), SENSITIVE_REVEAL(WORKFLOW);

    private final PermissionArea area;

    PermissionCode(final PermissionArea area) {
        this.area = area;
    }

    public PermissionArea area() {
        return area;
    }

    /** The area's code for {@code action}, such as {@code RECORD_READ}; empty when the area has none (AUDIT_WRITE). */
    public static Optional<PermissionCode> of(final PermissionArea area, final CrudAction action) {
        return find(area.name() + "_" + action.name());
    }

    /** The catalogue code with this name; empty for a retired or unknown code. */
    public static Optional<PermissionCode> find(final String code) {
        return Arrays.stream(values()).filter(candidate -> candidate.name().equals(code)).findFirst();
    }

    /** The codes of one area, by name. */
    public static List<String> namesIn(final PermissionArea area) {
        return Arrays.stream(values()).filter(code -> code.area == area).map(Enum::name).toList();
    }
}
