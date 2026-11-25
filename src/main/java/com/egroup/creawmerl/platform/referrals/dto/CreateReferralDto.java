package com.egroup.creawmerl.platform.referrals.dto;

import com.egroup.creawmerl.shared.util.UserMessages;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/**
 * A referral made on the portal ({@code POST /referrals}). Without {@code toPartnerInstitutionId} it is
 * internal and goes to {@code toProjectId}, which defaults to the destination pillar's project.
 */
@Getter
@Builder
@Jacksonized
public class CreateReferralDto {

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer enrollmentId;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer fromPillarId;

    @NotNull(message = UserMessages.REQUIRED)
    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer toPillarId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer toProjectId;

    @Positive(message = UserMessages.NOT_A_VALID_ID)
    private final Integer toPartnerInstitutionId;

    private final String triggerReason;
    private final String notes;
}
