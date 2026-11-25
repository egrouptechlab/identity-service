package com.egroup.creawmerl.reporting.model;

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
@Table(name = "narrative_report")
@Getter
@Setter
public class NarrativeReport extends BaseEntity {

    public static final String TABLE = "narrative_report";

    @Column(name = "project_id")
    private Integer projectId;

    @Column(name = "reporting_period_start")
    private LocalDate reportingPeriodStart;

    @Column(name = "reporting_period_end")
    private LocalDate reportingPeriodEnd;

    @Column(name = "submitted_date")
    private LocalDate submittedDate;

    @Column(name = "report_status")
    private String reportStatus = ReportStatus.PENDING.value();

    @Column(name = "notes")
    private String notes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
