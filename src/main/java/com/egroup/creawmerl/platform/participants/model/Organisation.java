package com.egroup.creawmerl.platform.participants.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * A women's rights organisation CREAW works with, the other kind of beneficiary: the
 * {@code organisation} table. It is enrolled in the WROs pillar like a participant. Its due
 * diligence is set only by the assessments in {@code wros}, never through the organisation routes.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "organisation")
@Getter
@Setter
public class Organisation extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "organisation";

    /** The pillar organisations belong to; their permissions are checked on it. */
    public static final String PILLAR_CODE = "WROS";

    /** Before any assessment. */
    public static final String DUE_DILIGENCE_NOT_STARTED = "NOT_STARTED";
    public static final String DUE_DILIGENCE_IN_PROGRESS = "IN_PROGRESS";
    public static final String DUE_DILIGENCE_PASSED = "PASSED";

    @Column(name = "name")
    private String name;

    /** An UPPER_SNAKE code such as {@code NGO}. */
    @Column(name = "legal_form")
    private String legalForm;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "ward_id")
    private Integer wardId;

    @Column(name = "address")
    private String address;

    @Column(name = "board_size")
    private Integer boardSize;

    @Column(name = "board_women_count")
    private Integer boardWomenCount;

    @Column(name = "board_youth_count")
    private Integer boardYouthCount;

    @Column(name = "has_bank_account")
    private Boolean hasBankAccount;

    @Column(name = "financial_mgmt_notes")
    private String financialMgmtNotes;

    /** An UPPER_SNAKE code; {@link #DUE_DILIGENCE_NOT_STARTED} until {@code wros} assesses the organisation. */
    @Column(name = "due_diligence_status")
    private String dueDiligenceStatus = DUE_DILIGENCE_NOT_STARTED;

    @Column(name = "due_diligence_date")
    private LocalDate dueDiligenceDate;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
