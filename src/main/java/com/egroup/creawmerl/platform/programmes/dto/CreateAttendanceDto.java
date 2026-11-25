package com.egroup.creawmerl.platform.programmes.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

@Getter
@Builder
@Jacksonized
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class CreateAttendanceDto {
    @Positive
    private final Integer participantId;

    @Positive
    private final Integer groupMemberId;

    @Pattern(regexp = ValidationPatterns.NOT_BLANK)
    @Size(max = 160)
    private final String attendeeName;

    @AssertTrue(message = "Choose exactly one participant, group member or walk-in name.")
    @JsonIgnore
    public boolean isAttendeeSelectionValid() {
        return (participantId == null ? 0 : 1) + (groupMemberId == null ? 0 : 1) + (attendeeName == null ? 0 : 1) == 1;
    }
}
