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
 * The generated id and the two timestamps every table has. Tables with a status extend
 * {@link StatusEntity}.
 *
 * <p>Unlike payout and collection, the timestamps are {@link Instant}s that the services set, not
 * Hibernate's {@code @CreationTimestamp}/{@code @UpdateTimestamp}. The portal echoes
 * {@code updatedAt} back on each edit, and {@code RowVersions} compares it exactly, so the value
 * returned must equal the one stored: both default to now at database precision
 * ({@link DbTime}), and a service that edits a row moves {@code updatedAt} with
 * {@code RowVersions.nextUpdatedAt}.</p>
 */
@MappedSuperclass
@Getter
@Setter
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = DbTime.now(Clock.systemUTC());

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = DbTime.now(Clock.systemUTC());
}
