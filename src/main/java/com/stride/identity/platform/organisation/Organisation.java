package com.stride.identity.platform.organisation;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.platform.reference.Country;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * {@code identity.sql}'s {@code organisation} table: a business known to the platform. A merchant is
 * an organisation with a {@code psp} KYB product row; its stage and effective status are derived by
 * the merchant module on every read, never stored here.
 */
@Entity
@Table(name = "organisation")
@Getter
@Setter
@NoArgsConstructor
public class Organisation extends StatusEntity<OrganisationStatus> {
    @Column(name = "legal_name", nullable = false)
    private String legalName;

    @Column(name = "trading_name", nullable = false)
    private String tradingName;

    @Column(name = "organisation_type", nullable = false)
    private String organisationType;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "tax_number")
    private String taxNumber;

    @Column(name = "email")
    private String email;

    @Column(name = "phone_number")
    private String phoneNumber;

    @Column(name = "website")
    private String website;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "country_id", nullable = false)
    private Country country;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

}
