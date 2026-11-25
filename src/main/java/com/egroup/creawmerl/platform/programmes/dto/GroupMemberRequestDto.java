package com.egroup.creawmerl.platform.programmes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;
import java.time.LocalDate;

@Getter
@Builder
@Jacksonized
public class GroupMemberRequestDto {
    @NotBlank
    @Size(max = 160)
    private final String name;

    @Positive
    private final Integer participantId;

    @NotNull(groups = GroupMemberAddition.class)
    private final LocalDate joinedOn;
}
