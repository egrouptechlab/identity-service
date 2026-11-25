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

/** A WEE grant award, created when its application is approved: the {@code wee_grant_awards} table. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "wee_grant_awards")
@Getter
@Setter
public class WeeGrantAward extends BaseEntity {

    public static final String TABLE = "wee_grant_awards";

    @Column(name = "application_id")
    private Integer applicationId;

    @Column(name = "amount_awarded")
    private BigDecimal amountAwarded;

    @Column(name = "currency")
    private String currency = "KES";

    @Enumerated(EnumType.STRING)
    @Column(name = "business_sector")
    private BusinessSector businessSector;

    @Column(name = "contract_start")
    private LocalDate contractStart;

    @Column(name = "contract_end")
    private LocalDate contractEnd;

    @Enumerated(EnumType.STRING)
    @Column(name = "grant_lifecycle_status")
    private GrantLifecycleStatus grantLifecycleStatus = GrantLifecycleStatus.ACTIVE;

    @Column(name = "contract_document_id")
    private Integer contractDocumentId;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
