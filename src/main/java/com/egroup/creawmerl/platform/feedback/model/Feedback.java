package com.egroup.creawmerl.platform.feedback.model;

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
 * One piece of participant feedback, from any channel: the {@code feedback} table. What the participant
 * sent is fixed once saved (every field here is {@code updatable = false}); the only later change is the
 * shared {@code status}, set to {@code INACTIVE} when a newer rating of the same session replaces it.
 * Problem reports and call-back requests are worked through their {@link FeedbackFollowUp}.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "feedback")
@Getter
@Setter
public class Feedback extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "feedback";

    /** The short reference shown to the participant, made by the channel. */
    @Column(name = "reference", updatable = false)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(name = "feedback_type", updatable = false)
    private FeedbackType feedbackType;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_channel", updatable = false)
    private FeedbackChannel sourceChannel;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_mode", updatable = false)
    private SourceMode sourceMode;

    /** The channel's key for one finished flow, so a retried submission finds this row. */
    @Column(name = "source_ref", updatable = false)
    private String sourceRef;

    @Enumerated(EnumType.STRING)
    @Column(name = "identified_by", updatable = false)
    private IdentifiedBy identifiedBy;

    @Column(name = "participant_id", updatable = false)
    private Integer participantId;

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Column(name = "pillar_id", updatable = false)
    private Integer pillarId;

    @Column(name = "programme_group_id", updatable = false)
    private Integer programmeGroupId;

    /** What a rating is about, in its owning module (with {@link #subjectId}); empty for other types. */
    @Enumerated(EnumType.STRING)
    @Column(name = "subject_type", updatable = false)
    private FeedbackSubject subjectType;

    @Column(name = "subject_id", updatable = false)
    private Integer subjectId;

    @Column(name = "partner_institution_id", updatable = false)
    private Integer partnerInstitutionId;

    @Column(name = "county_id", updatable = false)
    private Integer countyId;

    @Column(name = "rating", updatable = false)
    private Integer rating;

    /** A problem category or a call-back reason, from {@code merl.feedback.*}. */
    @Column(name = "category_code", updatable = false)
    private String categoryCode;

    /** The flow's other answers, keyed by question code. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "answers", updatable = false)
    private Map<String, String> answers;

    @Column(name = "comment", updatable = false)
    private String comment;

    /** Kept only when the caller said it is safe to call this number. */
    @Column(name = "callback_phone", updatable = false)
    private String callbackPhone;

    @Column(name = "callback_time", updatable = false)
    private String callbackTime;

    @Column(name = "language", updatable = false)
    private String language;

    /** When the participant finished the flow, not when the row was saved. */
    @Column(name = "submitted_at", updatable = false)
    private Instant submittedAt;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
