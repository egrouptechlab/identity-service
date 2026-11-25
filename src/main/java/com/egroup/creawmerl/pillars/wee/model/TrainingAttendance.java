package com.egroup.creawmerl.pillars.wee.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** Weekly attendance and practical assessment for a WEE training placement. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "skilling_training_attendance")
@Getter
@Setter
public class TrainingAttendance extends BaseEntity {

    public static final String TABLE = "training_attendance";

    @Column(name = "training_enrollment_id", updatable = false)
    private Integer trainingEnrollmentId;

    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Column(name = "week_label")
    private String weekLabel;

    @Column(name = "week_no")
    private Integer weekNo;

    @Column(name = "recorded_on")
    private LocalDate recordedOn;

    @Column(name = "days_attended")
    private String daysAttended;

    @Column(name = "practical_assessment")
    private String practicalAssessment;

    @Column(name = "trainer_notes")
    private String trainerNotes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
