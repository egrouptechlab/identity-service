package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

/** The answers of {@code WEE_GRANT_APPLICATION} (mobile contract): the WEE project and the amount asked for. */
@Data
public class GrantApplicationAnswersDto {
    @NotNull(message = UserMessages.VALUE_REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private Integer projectId;

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    @Positive(message = "Enter an amount greater than 0.")
    @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.")
    private BigDecimal requestedAmount;
}
