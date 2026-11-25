package com.egroup.creawmerl.pillars.wee.model;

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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A WEE participant's graduation, one per enrolment: the {@code wee_graduations} table. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wee_graduations")
@Getter
@Setter
public class WeeGraduation extends BaseEntity {

    public static final String TABLE = "wee_graduations";

    @Column(name = "enrollment_id")
    private Integer enrollmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "graduation_status")
    private GraduationStatus graduationStatus;

    @Column(name = "recommended_by")
    private Integer recommendedBy;

    @Column(name = "recommended_at")
    private Instant recommendedAt;

    @Column(name = "recommended_in_bds_visit_id")
    private Integer recommendedInBdsVisitId;

    @Column(name = "approved_by")
    private Integer approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "client_id", columnDefinition = "CHAR(36)")
    private String clientId;

    @Column(name = "graduation_date")
    private LocalDate graduationDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_status_at_exit")
    private BusinessStatus businessStatusAtExit;

    @Column(name = "monthly_revenue_at_exit")
    private BigDecimal monthlyRevenueAtExit;

    @Column(name = "people_employed")
    private Integer peopleEmployed;

    @Column(name = "is_saving_regularly")
    private Boolean savingRegularly;

    @Column(name = "officer_remarks")
    private String officerRemarks;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
