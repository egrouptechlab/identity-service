package com.egroup.creawmerl.reporting.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class ReportDocumentResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final String status;

    private final String statusDescription;

    @JsonProperty("isDeleted")
    private final boolean deleted;

    private final String ownerType;

    private final Integer ownerId;

    private final Integer participantId;

    private final String documentType;

    private final Integer pageCount;

    private final String verificationStatus;

    private final String fileUrl;
}
