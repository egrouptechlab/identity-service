package com.stride.identity.platform.organisation;

import com.stride.identity.platform.reference.Country;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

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
public class Organisation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version_number", nullable = false)
    private long versionNumber;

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

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "status_description")
    private String statusDescription;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
