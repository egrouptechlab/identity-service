package com.egroup.creawmerl.platform.audit.repository;

import com.egroup.creawmerl.platform.audit.model.AuditLog;
import com.egroup.creawmerl.platform.audit.write.AuditAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Read access to {@code audit_logs}; the table is insert-only, written by {@code AuditWriter} through JDBC. */
public interface AuditLogRepository extends JpaRepository<AuditLog, Integer>, JpaSpecificationExecutor<AuditLog> {

    /** Every entry for one row, oldest first. */
    List<AuditLog> findByEntityTypeAndEntityIdOrderByIdAsc(String entityType, Integer entityId);

    Optional<AuditLog> findFirstByEntityTypeAndEntityIdAndActionOrderByIdAsc(
            String entityType, Integer entityId, AuditAction action);

    List<AuditLog> findByEntityTypeAndEntityIdInAndActionOrderByIdAsc(
            String entityType, Collection<Integer> entityIds, AuditAction action);
}
