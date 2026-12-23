package com.stride.identity.auth.model;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ActiveStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

/**
 * One customer's current email-verification challenge. Only the token hash is stored; expiry,
 * consumption, and a row lock on load (see the repository) protect one-time redemption and concurrent resends.
 */
@Entity
@Table(name = "customer_email_verification")
@Getter
@Setter
public class CustomerEmailVerification extends StatusEntity<ActiveStatus> {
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
        setStatus(ActiveStatus.ACTIVE);
    }
}
