package com.egroup.creawmerl.platform.programmes.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** An SRHR group or WEE training cohort, with a separate approval lifecycle. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "programme_group")
@Getter
@Setter
public class ProgrammeGroup extends BaseEntity {
    public static final String TABLE = "programme_group";

    @Column(name = "group_code")
    private String groupCode;

    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Column(name = "project_id")
    private Integer projectId;

    private String name;

    @Column(name = "type_code")
    private String typeCode;

    @Column(name = "ward_id")
    private Integer wardId;

    private String venue;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status")
    private GroupApprovalStatus approvalStatus = GroupApprovalStatus.PENDING;
    @Column(name = "submitted_by")
    private Integer submittedBy;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "approved_by")
    private Integer approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
