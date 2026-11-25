package com.egroup.creawmerl.pillars.wee.dto;

import com.egroup.creawmerl.pillars.wee.model.BusinessStatus;
import com.egroup.creawmerl.pillars.wee.model.GraduationStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** A WEE graduation as the portal reads it, with the participant and the people who recommended and decided it. */
@Getter
@Builder
public class GraduationResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final GraduationStatus graduationStatus;
    private final Integer recommendedBy;
    private final String recommendedByName;
    private final Instant recommendedAt;
    private final Integer recommendedInBdsVisitId;
    private final Integer approvedBy;
    private final String approvedByName;
    private final Instant approvedAt;
    private final String rejectionReason;
    private final LocalDate graduationDate;
    private final BusinessStatus businessStatusAtExit;
    private final BigDecimal monthlyRevenueAtExit;
    private final Integer peopleEmployed;
    private final Boolean savingRegularly;
    private final String officerRemarks;
}
