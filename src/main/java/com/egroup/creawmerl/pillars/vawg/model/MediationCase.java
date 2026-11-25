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

import java.time.LocalDate;

/**
 * A VAWG mediation: the {@code vawg_mediation_cases} table. It is open until {@code outcome} and
 * {@code closedDate} are set together; an escalated one points to the legal case opened from it.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_mediation_cases")
@Getter
@Setter
public class MediationCase extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "mediation_case";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type")
    private CaseType caseType;

    @Column(name = "opened_date")
    private LocalDate openedDate;

    @Column(name = "mediator")
    private String mediator;

    @Column(name = "respondent_name")
    private String respondentName;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome")
    private MediationCaseOutcome outcome;

    @Column(name = "agreement_terms")
    private String agreementTerms;

    @Column(name = "escalated_to_legal_case_id")
    private Integer escalatedToLegalCaseId;

    @Column(name = "closed_date")
    private LocalDate closedDate;

    public boolean isOpen() {
        return outcome == null;
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
