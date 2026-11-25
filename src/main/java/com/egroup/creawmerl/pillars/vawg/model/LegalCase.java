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
 * A VAWG survivor's legal case: the {@code vawg_legal_cases} table. Its court summary ({@code courtStatus},
 * {@code nextCourtDate}, {@code rulingDate}) and mediation summary ({@code mediationAttempted},
 * {@code mediationOutcome}) are kept by the server; it is closed once {@code courtStatus} is {@code CLOSED}.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_legal_cases")
@Getter
@Setter
public class LegalCase extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "legal_case";

    @Column(name = "enrollment_id", updatable = false)
    private Integer enrollmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type")
    private CaseType caseType;

    @Column(name = "court_name")
    private String courtName;

    @Column(name = "assigned_officer")
    private String assignedOfficer;

    @Column(name = "next_court_date")
    private LocalDate nextCourtDate;

    @Column(name = "court_file_number")
    private String courtFileNumber;

    @Column(name = "ob_number")
    private String obNumber;

    @Column(name = "counsellor")
    private String counsellor;

    @Column(name = "mediation_attempted")
    private boolean mediationAttempted;

    @Enumerated(EnumType.STRING)
    @Column(name = "mediation_outcome")
    private MediationCaseOutcome mediationOutcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "court_status")
    private CourtStatus courtStatus;

    @Column(name = "ruling_date")
    private LocalDate rulingDate;

    @Column(name = "outcome_notes")
    private String outcomeNotes;

    @Column(name = "advocate_professional_id")
    private Integer advocateProfessionalId;

    @Column(name = "opened_date")
    private LocalDate openedDate;

    @Column(name = "closed_date")
    private LocalDate closedDate;

    /** The app's {@code clientId} when the case was opened from the app's {@code VAWG_LEGAL} form. */
    @Column(name = "client_id", columnDefinition = "CHAR(36)", updatable = false)
    private String clientId;

    public boolean isClosed() {
        return courtStatus == CourtStatus.CLOSED;
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
