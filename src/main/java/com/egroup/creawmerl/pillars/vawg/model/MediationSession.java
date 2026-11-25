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
 * A sitting of a mediation: the {@code vawg_mediation_sessions} table. The server numbers them per mediation.
 * The app's form also records who was present and what was agreed.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_mediation_sessions")
@Getter
@Setter
public class MediationSession extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "mediation_session";

    @Column(name = "mediation_case_id", updatable = false)
    private Integer mediationCaseId;

    @Column(name = "session_no", updatable = false)
    private Integer sessionNo;

    @Column(name = "session_date")
    private LocalDate sessionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome")
    private MediationSessionOutcome outcome;

    @Column(name = "adjournment_reason")
    private String adjournmentReason;

    @Column(name = "next_session_date")
    private LocalDate nextSessionDate;

    @Column(name = "venue")
    private String venue;

    @Column(name = "mediator")
    private String mediator;

    @Column(name = "attended_by")
    private String attendedBy;

    @Column(name = "respondent_present")
    private Boolean respondentPresent;

    @Column(name = "notes")
    private String notes;

    /** The app's {@code clientId}, so a replayed record finds the same row. */
    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "parties_present")
    private List<MediationParty> partiesPresent;

    @Enumerated(EnumType.STRING)
    @Column(name = "agreement_outcome")
    private AgreementOutcome agreementOutcome;

    @Column(name = "agreement_terms")
    private String agreementTerms;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
