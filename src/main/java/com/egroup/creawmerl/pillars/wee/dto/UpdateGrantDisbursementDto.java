package com.egroup.creawmerl.pillars.wee.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code PATCH /grants/:id/disbursements/:disbursementId}: each field left out stays; an empty {@code notes} clears it. */
public record UpdateGrantDisbursementDto(
        @Positive(message = "Enter an amount greater than 0.") @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.") BigDecimal amount,
        LocalDate disbursementDate,
        String notes) {
}
