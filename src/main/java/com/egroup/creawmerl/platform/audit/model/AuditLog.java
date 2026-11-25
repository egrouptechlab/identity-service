package com.egroup.creawmerl.platform.audit.model;

import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.audit.write.AuditSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * One row of {@code audit_logs}: who changed what, when, through which route, with the full
 * before/after state. The only audit table (plan, Database). Rows are written by
 * {@code AuditWriter} (for entity writes, through {@code AuditEntityListener}) in the same
 * transaction as the change they record, and never updated.
 *
 * <p>Unlike the other tables it has no status or soft-delete columns, so it does not extend
 * {@code BaseEntity}.</p>
 */
@Entity
@Table(name = "audit_logs")
@Getter
@Setter
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    /** Logical table name, e.g. {@code user}, {@code user_role}, {@code legal_case}. */
    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "entity_id")
    private Integer entityId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action")
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "source")
    private AuditSource source;

    /** User id; {@code null} for a system actor. */
    @Column(name = "performed_by")
    private Integer performedBy;

    @Column(name = "performed_at")
    private Instant performedAt;

    /** Route template ({@code /admin/users/:id}), never the concrete path. */
    @Column(name = "endpoint")
    private String endpoint;

    /** Event or operation name, for rows not written by an HTTP request. */
    @Column(name = "event_name")
    private String eventName;

    @Column(name = "input_payload")
    private String inputPayload;

    @Column(name = "previous_state")
    private String previousState;

    @Column(name = "new_state")
    private String newState;
}
