package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Builder
@Jacksonized
public class GroupAttendanceRequestDto {
    @NotNull
    private final UUID clientId;

    @NotNull
    @Positive
    private final Integer sessionId;

    @NotNull
    @Valid
    private final GroupAttendanceAnswersDto answers;
    private final List<@NotNull @Valid FieldDocumentRequestDto> documents;

    @NotNull
    private final Instant occurredAt;
}
