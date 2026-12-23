package com.stride.identity.platform.reference;

import com.stride.identity.shared.persistence.StatusEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** `identity.sql`'s `currency` table. Read-only reference data for every module. */
@Entity
@Table(name = "currency")
@Getter
@NoArgsConstructor
public class Currency extends StatusEntity<ActiveStatus> {
    @Column(name = "currency_code", nullable = false)
    private String currencyCode;

    @Column(name = "numeric_code", nullable = false)
    private String numericCode;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "minor_units", nullable = false)
    private Integer minorUnits;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled;
}
