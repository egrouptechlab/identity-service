package com.egroup.creawmerl.pillars.wros.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wros_assessment_scores")
@Getter
@Setter
public class OrganisationAssessmentScore extends BaseEntity {

    public static final String TABLE = "organisation_assessment_score";

    @Column(name = "assessment_id", updatable = false)
    private Integer assessmentId;

    @Column(name = "criterion_id", updatable = false)
    private Integer criterionId;

    @Column(name = "score")
    private Integer score;

    @Column(name = "notes")
    private String notes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
