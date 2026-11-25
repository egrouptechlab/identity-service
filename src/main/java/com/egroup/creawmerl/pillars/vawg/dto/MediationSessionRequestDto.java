package com.egroup.creawmerl.pillars.vawg.dto;

import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A field capture of the app's {@code VAWG_MEDIATION_SESSION} form: its answers, the app's {@code clientId} and when it happened. */
@Getter
@Builder
@Jacksonized
public class MediationSessionRequestDto {

    @NotNull
    private final UUID clientId;

    @NotNull
    @Valid
    private final MediationSessionAnswersDto answers;

    @Builder.Default
    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private final List<@NotNull @Valid FieldDocumentRequestDto> documents = List.of();

    @NotNull
    private final Instant occurredAt;
}
