package com.egroup.creawmerl.pillars.vawg.model;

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

/**
 * A service path opened on a VAWG enrolment: the {@code vawg_enrollment_service_paths} table. One row per
 * enrolment and path; it is open while {@code closedAt} is {@code null}, and re-opening clears the close.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_enrollment_service_paths")
@Getter
@Setter
public class EnrollmentServicePath extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "enrollment_service_path";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "path_code", updatable = false)
    private ServicePath pathCode;

    @Column(name = "added_at")
    private Instant addedAt;

    @Column(name = "added_by")
    private Integer addedBy;

    @Column(name = "closed_at")
    private Instant closedAt;

    /** The {@code STAGE_CLOSE_OUTCOME} code the path was closed with. */
    @Column(name = "close_outcome_code")
    private String closeOutcomeCode;

    public boolean isOpen() {
        return closedAt == null;
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
