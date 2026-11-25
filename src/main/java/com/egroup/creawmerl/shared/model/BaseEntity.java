package com.egroup.creawmerl.shared.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Transient;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * The columns every table in {@code creaw.sql} has (except {@code audit_logs}): {@code id}, {@code created_at},
 * {@code updated_at}, {@code status}, {@code status_description} and {@code is_deleted}.
 *
 * <ul>
 *     <li>Timestamps are {@link Instant}s, stored in UTC ({@code hibernate.jdbc.time_zone}) and
 *     written as ISO-8601 with {@code Z}.</li>
 *     <li>{@code status} is text in the schema: the shared lifecycle in {@link RecordStatus}, or a
 *     table's own workflow named in that table's enum ({@code UserStatus}).</li>
 *     <li>Deletes are soft: {@code is_deleted = true}. Rows are never removed.</li>
 *     <li>Audited entities register {@code AuditEntityListener} and name their audit
 *     {@code entity_type}; {@link #loadedState} is that listener's snapshot of the row as loaded.</li>
 * </ul>
 *
 * <p>Getters and setters only (no Lombok {@code @Data}): generated {@code equals}/{@code hashCode}
 * over mutable JPA state cause subtle bugs in collections and proxies.</p>
 */
@Getter
@Setter
@MappedSuperclass
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false)
    private Integer id;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "status")
    private String status = RecordStatus.ACTIVE.name();

    @Column(name = "status_description")
    private String statusDescription;

    @Column(name = "is_deleted")
    private boolean deleted;

    /** The row as last loaded or written, kept by the audit listener as the next change's previous state. */
    @Transient
    @JsonIgnore
    private JsonNode loadedState;

    /** The logical table name stored as the audit {@code entity_type} ({@code user}, {@code legal_case}). */
    public abstract String getAuditEntity();

    /** {@code true} when the row is not soft-deleted and its status is {@code ACTIVE}. */
    public boolean isActive() {
        return !deleted && RecordStatus.ACTIVE.name().equals(status);
    }
}
