package com.egroup.creawmerl.platform.programmes.dto;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

/**
 * PATCH {@code /activity-topics/:id}: a field left out is unchanged; an empty string clears an
 * optional text field. The {@code activity_type_id} is fixed after create: sending a different one is refused.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Data
@Jacksonized
public class UpdateActivityTopicDto {

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer activityTypeId;

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.NAME_NOT_EMPTY)
    @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String name;

    private String description;

    @Min(value = 1, message = "Use 1 or more.")
    private Integer sequenceNo;

    private RecordStatus status;

    @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String statusDescription;
}
