package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.BusinessSector;
import com.egroup.creawmerl.pillars.wee.model.GrantLifecycleStatus;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.extern.jackson.Jacksonized;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** The award an approved application created, with what has been paid on it. */
@Builder
@Getter
@EqualsAndHashCode
@ToString
@Jacksonized
public class GrantAwardResponseDto {

    private final Integer id;

    private final Instant createdAt;

    private final Instant updatedAt;

    private final Integer applicationId;

    private final BigDecimal amountAwarded;

    private final String currency;

    private final BusinessSector businessSector;

    private final LocalDate contractStart;

    private final LocalDate contractEnd;

    private final GrantLifecycleStatus grantLifecycleStatus;

    private final Integer contractDocumentId;

    private final BigDecimal totalPaid;
}
