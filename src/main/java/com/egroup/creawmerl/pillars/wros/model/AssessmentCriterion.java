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
@Table(name = "wros_assessment_criteria")
@Getter
@Setter
public class AssessmentCriterion extends BaseEntity {

    public static final String TABLE = "assessment_criterion";

    @Column(name = "instrument_id", updatable = false)
    private Integer instrumentId;

    @Column(name = "section")
    private String section;

    @Column(name = "label")
    private String label;

    @Column(name = "max_score")
    private Integer maxScore;

    @Column(name = "sort_order")
    private int sortOrder;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
