package com.egroup.creawmerl.platform.people.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** A service a professional offers ({@code LEGAL}, {@code MEDIATION}): the {@code partner_profession_service} table. */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "partner_profession_service")
@Getter
@Setter
public class PartnerProfessionService extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "partner_profession_service";

    /** The services that let a professional be assigned as an advocate or a mediator. */
    public static final String LEGAL = "LEGAL";
    /** See {@link #LEGAL}. */
    public static final String MEDIATION = "MEDIATION";

    @Column(name = "professional_id", updatable = false)
    private Integer professionalId;

    /** A {@code PROFESSION_SERVICE} code. */
    @Column(name = "service_code", updatable = false)
    private String serviceCode;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
