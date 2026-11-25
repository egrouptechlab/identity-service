package com.egroup.creawmerl.platform.referrals.dto;

import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/** A referral as the field app reads it ({@code Referral}): {@code status} is the app's name ({@code PENDING}, {@code REJECTED}…). */
@Getter
@Builder
public class FieldReferralResponseDto {

    private final Integer id;
    private final String clientId;
    private final Integer participantId;
    private final Integer fromPillarId;
    private final Integer toPillarId;
    private final String reason;
    private final String status;
    private final Instant referredAt;
    private final RecordedByDto referredBy;
    private final Instant respondedAt;
    private final RecordedByDto respondedBy;
}
