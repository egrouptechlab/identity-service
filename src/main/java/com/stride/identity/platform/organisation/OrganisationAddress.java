package com.stride.identity.platform.organisation;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ActiveStatus;
import com.stride.identity.platform.reference.Country;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** A soft-deletable address of a specific type, owned by an organisation and tied to a country. */
@Entity
@Table(name = "organisation_address")
@Getter
@Setter
public class OrganisationAddress extends StatusEntity<ActiveStatus> {
    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;
    @Column(name = "address_type", nullable = false)
    private String addressType;
    @Column(name = "address_line1", nullable = false)
    private String addressLine1;
    @Column(name = "address_line2")
    private String addressLine2;
    @Column(name = "city", nullable = false)
    private String city;
    @Column(name = "region")
    private String region;
    @Column(name = "postal_code")
    private String postalCode;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id", nullable = false)
    private Country country;
    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    /** A new row starts {@code ACTIVE}. */
    public OrganisationAddress() {
        setStatus(ActiveStatus.ACTIVE);
    }
}
