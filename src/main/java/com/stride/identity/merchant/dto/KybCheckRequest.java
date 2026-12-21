package com.stride.identity.merchant.dto;

import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;
import com.stride.identity.merchant.model.KybSubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Request to record or run a KYB check and its outcome. */
@Value
@Builder
@Jacksonized
public class KybCheckRequest {
    @NotNull
    KybSubjectType subjectType;
    @NotNull
    Long subjectId;
    @NotBlank
    String mode;
    String result;
    String note;
}
