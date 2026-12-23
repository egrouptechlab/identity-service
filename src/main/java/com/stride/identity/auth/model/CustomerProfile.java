package com.stride.identity.auth.model;

import com.stride.identity.shared.util.DbTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Shared customer identity attached to any verified user account type.
 */
@Entity
@Table(name = "customer_profile")
@Getter
@Setter
public class CustomerProfile {
    @Id
    @Column(name = "user_account_id")
    private Long userAccountId;
    @Column(name = "registered_at", nullable = false)
    private LocalDateTime registeredAt;

    /** Set like {@link com.stride.identity.shared.persistence.BaseEntity}'s; this table is keyed by its account, not a generated id. */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = DbTime.now(Clock.systemUTC());

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = DbTime.now(Clock.systemUTC());
}
