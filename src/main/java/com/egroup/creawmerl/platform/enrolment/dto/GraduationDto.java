package com.egroup.creawmerl.platform.enrolment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/** A WEE enrolment's graduation, as {@code wee} reports it (mobile contract, Enrolments). {@code rejectionReason} only on a rejection. */
@Getter
@Builder
public class GraduationDto {

    private final String status;
    private final Instant recommendedAt;
    private final Instant approvedAt;
    private final RecordedByDto approvedBy;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final String rejectionReason;
}
