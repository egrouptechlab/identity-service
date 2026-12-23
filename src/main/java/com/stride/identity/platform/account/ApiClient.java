package com.stride.identity.platform.account;

import com.stride.identity.shared.persistence.StatusEntity;
import com.stride.identity.platform.reference.ApiClientStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

/**
 * A machine principal owned by an organisation. Stores credential hashes, environment, token
 * policy, status, and the short-lived previous-secret hash used during credential rotation.
 */
@Entity
@Table(name = "api_client")
@Getter
@Setter
@NoArgsConstructor
public class ApiClient extends StatusEntity<ApiClientStatus> {
    @Column(name = "client_type", nullable = false)
    private String clientType;
    @Column(name = "organisation_id")
    private Long organisationId;
    @Column(name = "name", nullable = false)
    private String name;
    @Column(name = "environment", nullable = false)
    private String environment;
    @Column(name = "client_key", nullable = false)
    private String clientKey;
    @Column(name = "client_secret_hash")
    private String clientSecretHash;
    @Column(name = "previous_secret_hash")
    private String previousSecretHash;
    @Column(name = "previous_secret_expires_at")
    private Instant previousSecretExpiresAt;
    @Column(name = "last_used_at")
    private Instant lastUsedAt;
    @Column(name = "access_token_ttl_seconds", nullable = false)
    private int accessTokenTtlSeconds;
    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    /** Whether the secret replaced by the last rotation is still within its grace period at {@code now}. */
    public boolean hasUsablePreviousSecret(Instant now) {
        return previousSecretHash != null && previousSecretExpiresAt != null && previousSecretExpiresAt.isAfter(now);
    }
}
