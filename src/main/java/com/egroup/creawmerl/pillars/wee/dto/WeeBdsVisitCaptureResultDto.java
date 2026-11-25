package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * A captured WEE business-development support visit's identity, stored answers and documents.
 * {@code created} distinguishes a new capture from an idempotent replay of its {@code clientId}.
 */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class WeeBdsVisitCaptureResultDto {

    private final int id;

    private final String table;

    private final String formCode;

    private final String clientId;

    private final Instant createdAt;

    private final Map<String, Object> answers;

    private final List<DocumentResponseDto> documents;

    private final boolean created;
}
