package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Generic field-app record response for a WEE skills-training form. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class WeeFieldRecordResponseDto {

    private final int id;

    private final String formCode;

    private final String clientId;

    private final Map<String, Object> answers;

    private final List<Object> documents;

    private final Instant occurredAt;

    private final RecordedByDto recordedBy;

    private final Instant createdAt;
}
