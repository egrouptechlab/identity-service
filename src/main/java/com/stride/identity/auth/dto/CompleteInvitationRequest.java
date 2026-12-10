package com.stride.identity.auth.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CompleteInvitationRequest(@NotBlank String token,
                                        @NotBlank @Size(min = 12, max = 128) String password) {
    @Override public String toString() { return "CompleteInvitationRequest[]"; }
}
