package com.egroup.creawmerl.platform.enrolment.model;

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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

/**
 * A participant's (or a WRO's) place in one pillar's programme: the {@code enrollment} table. At most one
 * per participant and pillar. It holds the pillar status, the current stage of the field pipeline (the
 * stage events are its history) and the enrolment form's answers.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "enrollment")
@Getter
@Setter
public class Enrollment extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "enrollment";

    /** Set for a person; {@code organisationId} is set instead for a WRO. */
    @Column(name = "participant_id", updatable = false)
    private Integer participantId;

    @Column(name = "organisation_id", updatable = false)
    private Integer organisationId;

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    /** How the enrolment came in: {@code Intake} from the app, or the portal's own wording. */
    @Column(name = "entry_category")
    private String entryCategory;

    /** The app's {@code clientId} for the enrolment, so a replayed request finds the same row. */
    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "enrollment_status")
    private EnrollmentStatus enrollmentStatus;

    /** The stage reached; {@code null} before any stage and once past the last one. */
    @Column(name = "current_stage_id")
    private Integer currentStageId;

    /** The pillar's enrolment form answers, keyed by field code, as sent. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "answers")
    private Map<String, Object> answers;

    @Column(name = "enrolled_at", updatable = false)
    private Instant enrolledAt;

    @Column(name = "enrolled_by", updatable = false)
    private Integer enrolledBy;

    /** The latest enrolment, stage event or record, newest first in the caseload. */
    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    /** Moves {@code lastActivityAt} forward to {@code occurredAt}, never back. */
    public void recordActivity(final Instant occurredAt) {
        if (lastActivityAt == null || occurredAt.isAfter(lastActivityAt)) {
            lastActivityAt = occurredAt;
        }
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
