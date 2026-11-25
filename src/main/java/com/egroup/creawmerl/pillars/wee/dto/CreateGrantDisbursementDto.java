package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code POST /grants/:id/disbursements}: a payment on the application's award. */
public record CreateGrantDisbursementDto(
        @NotNull(message = UserMessages.VALUE_REQUIRED) @Positive(message = "Enter an amount greater than 0.")
        @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.") BigDecimal amount,
        @NotNull(message = UserMessages.VALUE_REQUIRED) LocalDate disbursementDate,
        String notes) {
}
