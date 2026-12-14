package com.stride.identity.platform.reference;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** `identity.sql`'s `country` table. Read-only reference data for every module. */
@Entity
@Table(name = "country")
@Getter
@NoArgsConstructor
public class Country {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "country_code", nullable = false)
    private String countryCode;

    @Column(name = "alpha3_code", nullable = false)
    private String alpha3Code;

    @Column(name = "numeric_code", nullable = false)
    private String numericCode;

    @Column(name = "name", nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "currency_id", nullable = false)
    private Currency currency;

    @Column(name = "dial_code", nullable = false)
    private String dialCode;

    @Column(name = "national_number_length", nullable = false)
    private Integer nationalNumberLength;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;
}
