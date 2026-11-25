package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Field capture of a participant's WEE grant application and its supporting documents. */
@Getter
@Builder
@Jacksonized
public class GrantApplicationRequestDto {
    @NotNull
    private final UUID clientId;

    @NotNull
    @Valid
    private final GrantApplicationAnswersDto answers;

    @Builder.Default
    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private final List<@NotNull @Valid FieldDocumentRequestDto> documents = List.of();

    @NotNull
    private final Instant occurredAt;
}
