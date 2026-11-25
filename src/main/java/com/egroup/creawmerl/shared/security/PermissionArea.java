package com.egroup.creawmerl.shared.security;

/**
 * What a permission covers, stored in {@code permission.module}. Pillar areas are held per pillar,
 * through the role assignment's {@code pillar_id}; the others only from an all-pillar assignment.
 */
public enum PermissionArea {
    /** The registry, enrolments, stage events, referrals, field submissions and organisations. */
    PARTICIPANT(true),
    /** A pillar's own records: VAWG cases and sessions, WEE training and grants, groups. */
    RECORD(true),
    /** Projects and their narrative reports. */
    REPORT(true),
    /** Approval steps where the maker and the checker are different people. */
    WORKFLOW(true),
    /** Users, roles, assignments and permissions. */
    USER(false),
    /** Delegated account and canonical-role administration, never domain-data access. */
    ACCESS(false),
    /** Master data, administered by admins: pillars, pipelines, locations, lookups, donors, partner
     * institutions and professionals. Any signed-in user reads it; changing it needs these codes. */
    MASTER_DATA(false),
    /** The audit and reveal logs. */
    AUDIT(false),
    /** Participant feedback from the channels (USSD, WhatsApp): reading it and working its follow-ups. */
    FEEDBACK(true),
    /** The private channel API ({@code /channel/*}), reached only by a third-party client session: the channels service. */
    CHANNEL(false);

    private final boolean perPillar;

    PermissionArea(final boolean perPillar) {
        this.perPillar = perPillar;
    }

    public boolean isPerPillar() {
        return perPillar;
    }
}
