package com.stride.identity.platform.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "merchant_account_invitation")
@Getter
@Setter
public class MerchantAccountInvitation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    /** Prevents concurrent invitation redemption or resend from silently overwriting each other. */
    @Version @Column(name = "version_number", nullable = false) private long versionNumber;
    @Column(name = "user_account_id", nullable = false) private Long userAccountId;
    @Column(name = "token_hash", nullable = false) private String tokenHash;
    @Column(name = "expires_at", nullable = false) private LocalDateTime expiresAt;
    @Column(name = "consumed_at") private LocalDateTime consumedAt;
    @Column(name = "last_issued_at") private LocalDateTime lastIssuedAt;
}
