package com.egroup.creawmerl.platform.programmes.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.AssertTrue;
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
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class CreateActivitySessionDto {
    @NotNull
    @Positive
    private final Integer activityTypeId;

    @Positive
    private final Integer activityTopicId;

    @Size(max = 200)
    private final String topic;

    @NotNull
    private final LocalDate sessionDate;

    @Size(max = 160)
    private final String venue;

    @Positive
    private final Integer enrollmentId;

    @Positive
    private final Integer facilitatorUserId;

    @Positive
    private final Integer facilitatorProfessionalId;
    private final String notes;

    @AssertTrue(message = "Choose exactly one staff or professional facilitator.")
    @JsonIgnore
    public boolean isFacilitatorSelectionValid() {
        return (facilitatorUserId == null) != (facilitatorProfessionalId == null);
    }
}
