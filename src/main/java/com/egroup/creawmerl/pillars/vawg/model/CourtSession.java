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

/** A court sitting of a legal case: the {@code vawg_court_sessions} table. The server numbers them per case. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "vawg_court_sessions")
@Getter
@Setter
public class CourtSession extends BaseEntity {

    /** Logical table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "court_session";

    @Column(name = "legal_case_id", updatable = false)
    private Integer legalCaseId;

    @Column(name = "session_no", updatable = false)
    private Integer sessionNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "session_type")
    private CourtSessionType sessionType;

    @Column(name = "session_date")
    private LocalDate sessionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome")
    private CourtSessionOutcome outcome;

    @Column(name = "adjournment_reason")
    private String adjournmentReason;

    @Column(name = "next_session_date")
    private LocalDate nextSessionDate;

    @Column(name = "court_name")
    private String courtName;

    @Column(name = "presiding_officer")
    private String presidingOfficer;

    @Column(name = "attended_by")
    private String attendedBy;

    @Column(name = "accused_present")
    private Boolean accusedPresent;

    @Column(name = "notes")
    private String notes;

    /** Whether this sitting delivered the judgment. */
    public boolean isJudgmentDelivered() {
        return outcome == CourtSessionOutcome.JUDGMENT_DELIVERED;
    }

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
