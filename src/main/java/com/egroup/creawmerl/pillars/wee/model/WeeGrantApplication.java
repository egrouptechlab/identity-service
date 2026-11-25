package com.egroup.creawmerl.pillars.wee.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A WEE grant application: the {@code wee_grants} table. Its {@code status} column holds the
 * {@link GrantApplicationStatus}, and the sign-off columns record who took each step.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wee_grants")
@Getter
@Setter
public class WeeGrantApplication extends BaseEntity {

    public static final String TABLE = "wee_grants";

    @Column(name = "project_id")
    private Integer projectId;

    @Column(name = "participant_id")
    private Integer participantId;

    @Column(name = "organisation_id")
    private Integer organisationId;

    @Column(name = "requested_amount")
    private BigDecimal requestedAmount;

    @Column(name = "application_document_id")
    private Integer applicationDocumentId;

    @Column(name = "notes")
    private String notes;

    @Column(name = "enrollment_id")
    private Integer enrollmentId;

    @Column(name = "client_id", columnDefinition = "CHAR(36)")
    private String clientId;

    @Column(name = "prepared_by")
    private Integer preparedBy;

    @Column(name = "prepared_at")
    private Instant preparedAt;

    @Column(name = "reviewed_by")
    private Integer reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "approved_by")
    private Integer approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    public GrantApplicationStatus getApplicationStatus() {
        return GrantApplicationStatus.valueOf(getStatus());
    }

    public void setApplicationStatus(final GrantApplicationStatus status) {
        setStatus(status.name());
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
