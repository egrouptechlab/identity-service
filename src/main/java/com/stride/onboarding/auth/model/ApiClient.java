package com.stride.onboarding.auth.model;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.List;

@Entity(name = "OnboardingApiClient")
@Table(name = "api_client")
@Getter @Setter @NoArgsConstructor
public class ApiClient {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "client_type", nullable = false)
    private String clientType;
    @Column(name = "organisation_id")
    private Long organisationId;
    @Column(name = "name", nullable = false)
    private String name;
    @Column(name = "environment", nullable = false)
    private String environment;
    @Column(name = "client_id", nullable = false)
    private String clientId;
    @Column(name = "client_secret_hash")
    private String clientSecretHash;
    @Column(name = "previous_secret_hash")
    private String previousSecretHash;
    @Column(name = "previous_secret_expires_at")
    private Instant previousSecretExpiresAt;
    @Column(name = "last_used_at")
    private Instant lastUsedAt;
    @Column(name = "allowed_ips", columnDefinition = "nvarchar(max)")
    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> allowedIps;
    @Column(name = "access_token_ttl_seconds", nullable = false)
    private int accessTokenTtlSeconds;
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
