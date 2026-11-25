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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.util.List;

/**
 * A VAWG survivor's risk assessment, recorded in the app: the {@code vawg_risk_assessments} table. Assessed by
 * a staff member, a partner professional, or a name typed in the app.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_risk_assessments")
@Getter
@Setter
public class RiskAssessment extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "risk_assessment";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    /** The app's {@code clientId}, so a replayed record finds the same row. */
    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @Column(name = "assessment_date")
    private LocalDate assessmentDate;

    @Column(name = "assessed_by_user_id")
    private Integer assessedByUserId;

    @Column(name = "assessed_by_professional_id")
    private Integer assessedByProfessionalId;

    @Column(name = "assessed_by_name")
    private String assessedByName;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level")
    private RiskLevel riskLevel;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "risk_factors")
    private List<RiskFactor> riskFactors;

    @Column(name = "is_in_immediate_danger")
    private boolean inImmediateDanger;

    @Column(name = "is_safe_to_return_home")
    private Boolean safeToReturnHome;

    @Column(name = "safety_plan")
    private String safetyPlan;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
