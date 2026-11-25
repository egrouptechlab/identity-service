package com.egroup.creawmerl.platform.people.model;

import com.egroup.creawmerl.platform.audit.write.AuditEntityListener;
import com.egroup.creawmerl.shared.model.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * An institution CREAW refers people to or trains them with: the {@code partner_institution} table.
 */
@Entity
@EntityListeners(AuditEntityListener.class)
@Table(name = "partner_institution")
@Getter
@Setter
public class PartnerInstitution extends BaseEntity {

    /** Table name, also the {@code entity_type} of its audit rows. */
    public static final String TABLE = "partner_institution";

    @Column(name = "name")
    private String name;

    @Column(name = "institution_type")
    private String institutionType;

    @Column(name = "county_id")
    private Integer countyId;

    @Column(name = "contact_details")
    private String contactDetails;

    @Override
    public String getAuditEntity() {
        return TABLE;
    }
}
