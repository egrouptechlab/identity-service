package com.egroup.creawmerl.platform.people.dto;

import com.egroup.creawmerl.platform.people.model.ProfessionType;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

/**
 * PATCH {@code /admin/professionals/:id}: a field left out is unchanged; an empty string clears an
 * optional one. The names can't be blanked.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
@Builder
@Data
@Jacksonized
public class UpdatePartnerProfessionalDto {

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String firstName;

    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String middleName;

    @Pattern(regexp = ValidationPatterns.NOT_BLANK, message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String lastName;

    private ProfessionType professionType;

    @Size(max = 255, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String serviceDescription;

    @Positive(message = UserMessages.WRONG_TYPE_OR_FORMAT)
    private Integer affiliatedInstitutionId;

    @Pattern(regexp = ValidationPatterns.CONTACT_PHONE_OR_EMPTY, message = "Use digits, spaces and + - ( ), 3 to 30 characters.")
    private String phoneNumber;

    @Email(message = "Use a valid email address.")
    @Pattern(regexp = ValidationPatterns.NOT_MASKED, message = "Send the full value, not a masked one.")
    @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String email;

    private String notes;

    private RecordStatus status;
}
