package com.egroup.creawmerl.pillars.wee.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A payment made on a grant award. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class GrantDisbursementResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final Integer grantId;

    private final BigDecimal amount;

    private final BigDecimal percentageOfTotal;

    private final LocalDate disbursementDate;

    private final String notes;
}
