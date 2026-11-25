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

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wee_grant_reports")
@Getter
@Setter
public class GrantReport extends BaseEntity {

    public static final String TABLE = "wee_grant_reports";

    @Column(name = "grant_award_id")
    private Integer grantAwardId;

    @Column(name = "reporting_period_start")
    private LocalDate reportingPeriodStart;

    @Column(name = "reporting_period_end")
    private LocalDate reportingPeriodEnd;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "submitted_date")
    private LocalDate submittedDate;

    @Column(name = "document_id")
    private Integer documentId;

    @Column(name = "notes")
    private String notes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
