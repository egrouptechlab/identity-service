package com.stride.identity.platform.audit;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Audit rows used by merchant profile reads and transactional audit writes. */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findByEntityTypeAndEntityIdAndActionInOrderByCreatedAtAscIdAsc(
            String entityType, Long entityId, Collection<String> actions);

    java.util.Optional<AuditLog> findFirstByEntityTypeAndEntityIdAndActionOrderByCreatedAtAscIdAsc(
            String entityType, Long entityId, String action);
}
