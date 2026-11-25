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
@Table(name = "wros_assessment_instruments")
@Getter
@Setter
public class AssessmentInstrument extends BaseEntity {

    public static final String TABLE = "assessment_instrument";

    @Column(name = "code")
    private String code;

    @Column(name = "name")
    private String name;

    @Column(name = "notes")
    private String notes;

    @Column(name = "scoring_scale")
    private String scoringScale;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
