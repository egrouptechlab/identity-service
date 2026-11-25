package com.egroup.creawmerl.platform.programmes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

@Getter
@Builder
@Jacksonized
public class GroupRejectionDto {
    @NotBlank
    @Size(max = 255)
    private final String reason;
}
