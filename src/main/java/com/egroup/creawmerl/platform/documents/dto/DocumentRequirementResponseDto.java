package com.egroup.creawmerl.platform.documents.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

/** A document a form asks for; {@code pillarId == null} applies to every pillar. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class DocumentRequirementResponseDto {

    private final Integer pillarId;

    private final String formCode;

    private final String documentType;

    private final boolean required;

    private final boolean canDefer;

    private final int order;

    private final String description;
}
