package com.stride.identity.audit;

import java.util.List;
import lombok.Builder;
import lombok.Getter;

/** Values the audit log's action and entity-type filters can take. */
@Getter
@Builder
public class AuditLogOptionsResponse {
    private final List<String> actions;
    private final List<String> entityTypes;
}
