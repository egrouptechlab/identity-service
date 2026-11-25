package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.BusinessSector;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

/** {@code PATCH /grants/:id/award}: each field left out stays as it is. */
public record UpdateGrantAwardDto(
        @Positive(message = "Enter an amount greater than 0.") @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.") BigDecimal amountAwarded,
        BusinessSector businessSector,
        LocalDate contractStart,
        LocalDate contractEnd) {
}
