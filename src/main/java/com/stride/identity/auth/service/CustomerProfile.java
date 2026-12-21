package com.stride.identity.auth.service;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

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
}
