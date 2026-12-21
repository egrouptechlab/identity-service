package com.stride.identity.auth.service;

import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

/**
 * One customer's current email-verification challenge. Only the token hash is stored; expiry,
 * consumption, and optimistic versioning protect one-time redemption and concurrent resends.
 */
@Entity
@Table(name = "customer_email_verification")
@Getter
@Setter
public class CustomerEmailVerification extends BaseEntity {
    /**
     * Prevents concurrent code redemption or resend from silently overwriting each other.
     */
    @Version
    @Column(name = "version_number", nullable = false)
    private long versionNumber;
    @Column(name = "user_account_id", nullable = false)
    private Long userAccountId;
    @Column(name = "token_hash", nullable = false)
    private String tokenHash;
    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;
    @Column(name = "last_issued_at")
    private LocalDateTime lastIssuedAt;

    /**
     * A new row starts {@code ACTIVE}.
     */
    public CustomerEmailVerification() {
        setStatus(StatusCodes.ACTIVE);
    }
}
