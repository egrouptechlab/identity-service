package com.stride.identity.platform.audit;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** Audit rows: transactional writes, merchant profile reads, list-row creators and the audit log route. */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {
    List<AuditLog> findByEntityTypeAndEntityIdAndActionInOrderByCreatedAtAscIdAsc(
            String entityType, Long entityId, Collection<String> actions);

    Optional<AuditLog> findFirstByEntityTypeAndEntityIdAndActionOrderByCreatedAtAscIdAsc(
            String entityType, Long entityId, String action);

    /** Every row with this action for these entities, oldest first: one page's creators in one query. */
    List<AuditLog> findByEntityTypeAndEntityIdInAndActionOrderByCreatedAtAscIdAsc(
            String entityType, Collection<Long> entityIds, String action);

    long countByCreatedAtGreaterThanEqual(Instant from);

    long countByCreatedAtGreaterThanEqualAndActionIn(Instant from, Collection<String> actions);
}
