package com.egroup.creawmerl.platform.referrals.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.UUID;

/**
 * A referral from the field app ({@code NewReferral}, {@code POST /field/referrals}): always internal, from the
 * participant's enrolment in {@code fromPillarId}. {@code clientId} makes a replayed request return the first one.
 */
@Getter
@Builder
@Jacksonized
public class CreateFieldReferralDto {

    @NotNull(message = UserMessages.REQUIRED)
    private final UUID clientId;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer participantId;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer fromPillarId;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer toPillarId;

    private final String reason;

    @NotNull(message = UserMessages.REQUIRED)
    private final Instant referredAt;
}
