package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.GrantApplicationStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

import java.math.BigDecimal;

/**
 * {@code POST /grants}: an application for a participant or an organisation. {@code status} is
 * {@code ACTIVE} (the default) or {@code PREPARED}, which counts the creator as the preparer.
 */
@Builder
@Data
@Jacksonized
public class CreateGrantApplicationDto {

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer projectId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer participantId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer organisationId;

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    @Positive(message = "Enter an amount greater than 0.")
    @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.")
    private BigDecimal requestedAmount;

    private String notes;

    private GrantApplicationStatus status;
}
