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

import java.time.Instant;

/**
 * One move of an enrolment through its pipeline: the {@code participant_stage_event} table. Events are
 * never changed except by the portal's review ({@code stage_event_status}); the field app's events are
 * the portal's field submissions.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "participant_stage_event")
@Getter
@Setter
public class ParticipantStageEvent extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "participant_stage_event";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    /** The stage the event is about; {@code null} only for {@code ADD_PATH}. */
    @Column(name = "stage_definition_id", updatable = false)
    private Integer stageDefinitionId;

    /** The app's {@code clientId} for the event, so a replayed request records it once. */
    @Column(name = "local_ref", updatable = false)
    private String localRef;

    /** When it happened on the device, or when the portal saved it. */
    @Column(name = "event_date", updatable = false)
    private Instant eventDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "stage_event_status")
    private StageEventStatus stageEventStatus = StageEventStatus.RECORDED;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_channel", updatable = false)
    private SourceChannel sourceChannel;

    @Column(name = "notes", updatable = false)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", updatable = false)
    private StageEventType eventType;

    /** The {@code VAWG_SERVICE_PATH} code an {@code ADD_PATH} opened. */
    @Column(name = "service_path_code", updatable = false)
    private String servicePathCode;

    /** The {@code STAGE_CLOSE_OUTCOME} code of a {@code CLOSE_STAGE}. */
    @Column(name = "outcome_code", updatable = false)
    private String outcomeCode;

    @Column(name = "recorded_by", updatable = false)
    private Integer recordedBy;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
