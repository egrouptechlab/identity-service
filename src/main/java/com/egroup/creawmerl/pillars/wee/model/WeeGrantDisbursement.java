package com.egroup.creawmerl.pillars.wee.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wee_grant_disbursements")
@Getter
@Setter
public class WeeGrantDisbursement extends BaseEntity {

    public static final String TABLE = "wee_grant_disbursements";

    @Column(name = "grant_id")
    private Integer grantId;

    @Column(name = "amount")
    private BigDecimal amount;

    @Column(name = "percentage_of_total")
    private BigDecimal percentageOfTotal;

    @Column(name = "disbursement_date")
    private LocalDate disbursementDate;

    @Column(name = "notes")
    private String notes;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
