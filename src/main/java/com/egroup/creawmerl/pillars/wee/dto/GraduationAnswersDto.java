package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.BusinessStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The answers of {@code WEE_GRADUATION} (mobile contract): the date and the business at exit. */
@Data
public class GraduationAnswersDto {

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    private LocalDate graduationDate;

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    private BusinessStatus businessStatusAtExit;

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    @PositiveOrZero(message = "Enter 0 or more.")
    @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.")
    private BigDecimal monthlyRevenueAtExit;

    @PositiveOrZero(message = "Enter 0 or more.")
    private Integer peopleEmployed;

    private Boolean savingRegularly;

    private String officerRemarks;
}
