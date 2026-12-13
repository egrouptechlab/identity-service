package com.stride.identity.reference;

import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes the actor, reference entity, and code for an on-demand delivery before peer calls start. */
@Service
@RequiredArgsConstructor
public class ReferenceDeliveryAudit {
    private final AuditWriter audit;

    @Transactional
    public void recordRequest(String entityType, long entityId, String code, AccessSession actor) {
        audit.record(AuditEntry.performedBy(actor)
                .action(AuditAction.REFERENCE_DELIVERY_REQUESTED)
                .entityType(entityType)
                .entityId(entityId)
                .newValues(Map.of("code", code))
                .build());
    }
}
