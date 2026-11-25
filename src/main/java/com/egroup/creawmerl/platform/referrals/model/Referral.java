package com.egroup.creawmerl.platform.referrals.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * A participant's move from one pillar to another pillar's project (internal) or to a partner institution
 * (external): the {@code referral} table. Its {@code status} column holds the {@link ReferralStatus}.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "referral")
@Getter
@Setter
public class Referral extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "referral";

    /** The enrolment in {@code fromPillarId} the participant is referred from. */
    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Column(name = "from_pillar_id", updatable = false)
    private Integer fromPillarId;

    @Column(name = "to_pillar_id", updatable = false)
    private Integer toPillarId;

    /** The stage the origin enrolment had reached when it was referred. */
    @Column(name = "from_stage_id", updatable = false)
    private Integer fromStageId;

    /** Set for an internal referral; {@code toPartnerInstitutionId} is set instead for an external one. */
    @Column(name = "to_project_id", updatable = false)
    private Integer toProjectId;

    @Column(name = "to_partner_institution_id", updatable = false)
    private Integer toPartnerInstitutionId;

    @Column(name = "trigger_reason")
    private String triggerReason;

    @Column(name = "notes")
    private String notes;

    /** The app's {@code clientId}, so a replayed request finds the same row. */
    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Column(name = "referred_by", updatable = false)
    private Integer referredBy;

    @Column(name = "referred_at", updatable = false)
    private Instant referredAt;

    @Column(name = "responded_by")
    private Integer respondedBy;

    @Column(name = "responded_at")
    private Instant respondedAt;

    public ReferralStatus getReferralStatus() {
        return ReferralStatus.valueOf(getStatus());
    }

    public void setReferralStatus(final ReferralStatus status) {
        setStatus(status.name());
    }

    /** Whether it is still waiting for an answer: the only status that may change. */
    public boolean isPending() {
        return getReferralStatus() == ReferralStatus.NEW;
    }

    /** Whether it goes to a partner institution rather than a CREAW pillar. */
    public boolean isExternal() {
        return toPartnerInstitutionId != null;
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
