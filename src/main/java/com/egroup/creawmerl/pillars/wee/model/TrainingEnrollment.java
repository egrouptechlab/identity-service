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

/** A skills-training placement for a participant enrolled in WEE. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "skilling_training_enrollments")
@Getter
@Setter
public class TrainingEnrollment extends BaseEntity {

    public static final String TABLE = "training_enrollment";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Column(name = "pathway")
    private String pathway;

    @Column(name = "partner_institution_id")
    private Integer partnerInstitutionId;

    @Column(name = "trainer_professional_id")
    private Integer trainerProfessionalId;

    @Column(name = "course_name")
    private String courseName;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "completion_date")
    private LocalDate completionDate;

    @Column(name = "training_status")
    private String trainingStatus = "ongoing";

    @Column(name = "current_work_status")
    private String currentWorkStatus;

    @Column(name = "workstation")
    private String workstation;

    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Column(name = "institution_name")
    private String institutionName;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
