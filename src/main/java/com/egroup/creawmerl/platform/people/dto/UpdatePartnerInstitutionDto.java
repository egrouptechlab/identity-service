package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

/**
 * PATCH {@code /partner-institutions/:id}: a field left out is unchanged; an empty string clears an
 * optional text field.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Data
@Jacksonized
public class UpdatePartnerInstitutionDto {

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.NAME_NOT_EMPTY)
    @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String name;

    @Pattern(regexp = ValidationPatterns.UPPER_SNAKE_CODE, message = "Use an institution type code, such as COURT.")
    @Size(max = 30, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String institutionType;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer countyId;

    @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String contactDetails;

    private RecordStatus status;

    @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String statusDescription;
}
