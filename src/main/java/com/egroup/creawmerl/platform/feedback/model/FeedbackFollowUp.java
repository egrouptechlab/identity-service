package com.egroup.creawmerl.platform.feedback.model;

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
 * Staff's work on a problem report or call-back request: the {@code feedback_follow_up} table, one row per
 * such feedback. Its {@code status} column holds the {@link FollowUpStatus}.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "feedback_follow_up")
@Getter
@Setter
public class FeedbackFollowUp extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "feedback_follow_up";

    @Column(name = "feedback_id", updatable = false)
    private Integer feedbackId;

    @Column(name = "assigned_to")
    private Integer assignedTo;

    @Column(name = "notes")
    private String notes;

    @Column(name = "last_handled_by")
    private Integer lastHandledBy;

    @Column(name = "last_handled_at")
    private Instant lastHandledAt;

    /** When it first reached {@code RESOLVED} or {@code CLOSED}, for the time-to-resolve figure. */
    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public FeedbackFollowUp() {
        setStatus(FollowUpStatus.NEW.name());
    }

    public FollowUpStatus getFollowUpStatus() {
        return FollowUpStatus.valueOf(getStatus());
    }

    public void setFollowUpStatus(final FollowUpStatus status) {
        setStatus(status.name());
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
