package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.BdsSupportType;
import com.egroup.creawmerl.pillars.wee.model.BusinessStatus;
import com.egroup.creawmerl.pillars.wee.model.FollowUpInterval;
import com.egroup.creawmerl.pillars.wee.model.GrantUtilisation;
import com.egroup.creawmerl.pillars.wee.model.RevenueTrend;
import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The answers of {@code WEE_BDS_VISIT} (mobile contract). */
@Data
public class BdsVisitAnswersDto {

    private LocalDate visitDate;

    private BdsSupportType supportType;

    @Size(max = 160, message = UserMessages.AT_MOST_MAX_CHARACTERS)
    private String mentor;

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    private BusinessStatus businessStatus;

    @NotNull(message = UserMessages.VALUE_REQUIRED)
    private RevenueTrend revenueTrend;

    @PositiveOrZero(message = "Enter 0 or more.")
    @Digits(integer = 12, fraction = 2, message = "Enter an amount with at most 2 decimals.")
    private BigDecimal revenueLastMonth;

    @PositiveOrZero(message = "Enter 0 or more.")
    private Integer peopleEmployed;

    private GrantUtilisation grantUtilised;

    private String keyChallenge;

    private FollowUpInterval nextFollowUp;

    private Boolean recommendForGraduation;
}
