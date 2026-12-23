package com.stride.identity.platform.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.stride.identity.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA mapping of the identity schema's {@code audit_log} table. */
@Entity
@Table(name = "audit_log")
@Getter
@Setter
@NoArgsConstructor
public class AuditLog extends BaseEntity {
    @Column(name = "user_account_id")
    private Long userAccountId;

    @Column(name = "api_client_id")
    private Long apiClientId;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "organisation_id")
    private Long organisationId;

    @Column(name = "channel")
    private String channel;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private Long entityId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_values", columnDefinition = "nvarchar(max)")
    private JsonNode oldValues;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_values", columnDefinition = "nvarchar(max)")
    private JsonNode newValues;

    @Column(name = "ip_address")
    private String ipAddress;

    @Column(name = "user_agent")
    private String userAgent;

}
