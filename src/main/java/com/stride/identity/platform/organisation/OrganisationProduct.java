package com.stride.identity.platform.organisation;

import com.stride.identity.platform.reference.Product;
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
 * `identity.sql`'s `organisation_product` table. Three meanings depending on which {@link Product}
 * row it points at: KYB (`product.code = 'psp'`, `product_role = 'MERCHANT'`) or a feature
 * (`PSP_COLLECTION`/`PSP_PAYOUT`) — `references/schema.md` explains the overload.
 */
@Entity
@Table(name = "organisation_product")
@Getter
@Setter
@NoArgsConstructor
public class OrganisationProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version_number", nullable = false)
    private long versionNumber;

    @Column(name = "organisation_id", nullable = false)
    private Long organisationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "product_role", nullable = false)
    private String productRole;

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
