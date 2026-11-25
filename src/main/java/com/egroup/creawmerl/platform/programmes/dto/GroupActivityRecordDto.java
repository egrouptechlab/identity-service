package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import lombok.Builder;
import lombok.Getter;
import java.time.Instant;
import java.util.List;

@Getter
@Builder
public class GroupActivityRecordDto<T> {
    private final int id;
    private final String formCode;
    private final String clientId;
    private final T answers;
    private final List<GroupActivityDocumentDto> documents;
    private final Instant occurredAt;
    private final RecordedByDto recordedBy;
    private final Instant createdAt;
}
