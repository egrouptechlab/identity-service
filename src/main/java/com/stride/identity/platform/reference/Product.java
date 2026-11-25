package com.stride.identity.platform.reference;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * `identity.sql`'s `product` table: `psp` (KYB), `PSP_COLLECTION`, `PSP_PAYOUT`. No seed rows
 * exist in `identity.sql` (`references/schema.md` -> Open questions, #4) — confirmed before
 * relying on them existing in a real database.
 */
@Entity
@Table(name = "product")
@Getter
@NoArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false)
    private String code;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;
}
