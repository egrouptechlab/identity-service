package com.stride.identity.shared.persistence;

import com.stride.identity.shared.util.DbTime;
import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import java.time.Clock;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

/**
 * The columns every business table has: its id, when the row was created and last changed, and its
 * status with an optional reason. Each entity decides which status values it allows.
 *
 * <p>Both timestamps default to the current time for a new row; a service that edits a row sets
 * {@code updatedAt} itself. {@code status} has no default here: a missing status must fail, not
 * become active.</p>
 */
@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "status_description")
    private String statusDescription;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = DbTime.now(Clock.systemUTC());

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = DbTime.now(Clock.systemUTC());
}
