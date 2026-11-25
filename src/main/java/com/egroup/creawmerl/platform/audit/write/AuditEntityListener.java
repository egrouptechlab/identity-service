package com.egroup.creawmerl.platform.audit.write;

import com.egroup.creawmerl.shared.model.BaseEntity;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PostUpdate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Records every insert and update of an audited entity ({@code @EntityListeners} on the entity)
 * as one {@code audit_logs} row, written by {@link AuditWriter} in the same transaction.
 *
 * <ul>
 *     <li>States are snake_case JSON snapshots of the entity's columns (fields, not getters),
 *     stored in full by the writer.</li>
 *     <li>The previous state is the snapshot taken when the row was loaded (or last written), so
 *     an update records the row as it really was before the change.</li>
 *     <li>The action follows {@link AuditAction#forUpdate}: setting {@code is_deleted} is a
 *     {@code DELETE}. Rows are never removed, so there is no remove callback.</li>
 * </ul>
 *
 * <p>Hibernate builds this listener through Spring, so it is an ordinary bean.</p>
 */
@Component
@RequiredArgsConstructor
public class AuditEntityListener {

    private static final ObjectMapper SNAPSHOT_MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.NONE)
            .setVisibility(PropertyAccessor.FIELD, JsonAutoDetect.Visibility.ANY);

    private final AuditWriter auditWriter;

    /** Keeps the row as loaded, so a later update can record what it looked like before. */
    @PostLoad
    public void rememberLoadedState(final BaseEntity entity) {
        entity.setLoadedState(snapshot(entity));
    }

    @PostPersist
    public void recordCreate(final BaseEntity entity) {
        writeAuditRow(entity, AuditAction.CREATE, null);
    }

    @PostUpdate
    public void recordUpdate(final BaseEntity entity) {
        JsonNode before = entity.getLoadedState();
        boolean wasDeleted = before != null && before.path("deleted").asBoolean();
        writeAuditRow(entity, AuditAction.forUpdate(wasDeleted, entity.isDeleted()), before);
    }

    private void writeAuditRow(final BaseEntity entity, final AuditAction action, final JsonNode before) {
        JsonNode after = snapshot(entity);
        auditWriter.recordChange(entity.getAuditEntity(), entity.getId(), action, before, after);
        entity.setLoadedState(after);
    }

    private static JsonNode snapshot(final BaseEntity entity) {
        return SNAPSHOT_MAPPER.valueToTree(entity);
    }
}
