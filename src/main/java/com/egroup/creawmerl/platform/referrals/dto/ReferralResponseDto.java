package com.egroup.creawmerl.platform.referrals.dto;

import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;

/**
 * A referral as the portal reads it: the row with the names of everything it links to. {@code destinationName}
 * is the partner institution for an external referral, otherwise the destination pillar; {@code destinationLabel}
 * says which ({@code Internal} or {@code External}).
 */
@Getter
@Builder
public class ReferralResponseDto {

    private final Integer id;
    private final Instant createdAt;
    private final Instant updatedAt;
    private final ReferralStatus status;
    private final Integer enrollmentId;
    private final Integer participantId;
    private final String participantName;
    private final Integer fromPillarId;
    private final String fromPillarName;
    private final Integer toPillarId;
    private final String toPillarName;
    private final Integer fromStageId;
    private final String fromStageName;
    private final Integer toProjectId;
    private final String toProjectName;
    private final Integer toPartnerInstitutionId;
    private final String toPartnerInstitutionName;
    private final String destinationName;
    private final String destinationLabel;
    private final String triggerReason;
    private final String notes;
    private final String clientId;
    private final RecordedByDto referredBy;
    private final Instant referredAt;
    private final RecordedByDto respondedBy;
    private final Instant respondedAt;
}
