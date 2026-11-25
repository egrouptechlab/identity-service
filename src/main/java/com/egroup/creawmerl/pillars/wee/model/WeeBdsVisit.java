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
import java.time.LocalDate;

/** A business development support visit to a WEE participant: the {@code wee_bds_visits} table. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wee_bds_visits")
@Getter
@Setter
public class WeeBdsVisit extends BaseEntity {

    public static final String TABLE = "wee_bds_visits";

    @Column(name = "enrollment_id")
    private Integer enrollmentId;

    @Column(name = "grant_award_id")
    private Integer grantAwardId;

    @Column(name = "client_id", columnDefinition = "CHAR(36)")
    private String clientId;

    @Column(name = "visit_no")
    private Integer visitNo;

    @Column(name = "visit_date")
    private LocalDate visitDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "support_type")
    private BdsSupportType supportType;

    @Column(name = "mentor_user_id")
    private Integer mentorUserId;

    @Column(name = "mentor_name")
    private String mentorName;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_status")
    private BusinessStatus businessStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "revenue_trend")
    private RevenueTrend revenueTrend;

    @Column(name = "revenue_last_month")
    private BigDecimal revenueLastMonth;

    @Column(name = "people_employed")
    private Integer peopleEmployed;

    @Enumerated(EnumType.STRING)
    @Column(name = "grant_utilisation")
    private GrantUtilisation grantUtilisation;

    @Column(name = "key_challenge")
    private String keyChallenge;

    @Enumerated(EnumType.STRING)
    @Column(name = "next_follow_up")
    private FollowUpInterval nextFollowUp;

    @Column(name = "next_follow_up_date")
    private LocalDate nextFollowUpDate;

    @Column(name = "recommend_graduation")
    private boolean recommendGraduation;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
