package com.egroup.creawmerl.platform.referrals.mapper;

import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.RecordedByDto;
import com.egroup.creawmerl.platform.referrals.dto.CreateFieldReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.CreateReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.FieldReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.NamedItemDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralOriginDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralNamesDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;

import static com.egroup.creawmerl.shared.util.MapUtils.getOrNull;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/** Builds referral rows from both channels and converts them to the portal's and the field app's referrals. */
@Component
public class ReferralMapper {

    /** A portal referral from {@code origin}; {@code toProjectId} is already defaulted, or {@code null} for an external one. */
    public Referral toNewReferral(final CreateReferralDto dto, final LiveEnrollmentDto origin, final Integer toProjectId, final Instant now) {
        Referral referral = newReferral(origin, dto.getToPillarId(), now);
        referral.setToProjectId(toProjectId);
        referral.setToPartnerInstitutionId(dto.getToPartnerInstitutionId());
        referral.setTriggerReason(trimToNull(dto.getTriggerReason()));
        referral.setNotes(trimToNull(dto.getNotes()));
        return referral;
    }

    /** A field referral from {@code origin}, always internal, with the app's {@code clientId} and time. */
    public Referral toNewReferral(final CreateFieldReferralDto dto, final LiveEnrollmentDto origin, final int toProjectId) {
        Referral referral = newReferral(origin, dto.getToPillarId(), dto.getReferredAt());
        referral.setToProjectId(toProjectId);
        referral.setTriggerReason(trimToNull(dto.getReason()));
        referral.setClientId(dto.getClientId().toString());
        return referral;
    }

    private static Referral newReferral(final LiveEnrollmentDto origin, final int toPillarId, final Instant referredAt) {
        Referral referral = new Referral();
        referral.setEnrollmentId(origin.id());
        referral.setFromPillarId(origin.pillarId());
        referral.setToPillarId(toPillarId);
        referral.setFromStageId(origin.currentStageId());
        referral.setReferredAt(referredAt);
        referral.setReferralStatus(ReferralStatus.NEW);
        return referral;
    }

    /** The portal's referral with the names it links to. */
    public ReferralResponseDto toResponseDto(final Referral referral, final ReferralNamesDto names) {
        String pillarName = getOrNull(names.getPillarNames(), referral.getToPillarId());
        String institutionName = getOrNull(names.getInstitutionNames(), referral.getToPartnerInstitutionId());
        Integer participantId = getOrNull(names.getParticipantIds(), referral.getEnrollmentId());
        return ReferralResponseDto.builder()
                .id(referral.getId())
                .createdAt(referral.getCreatedAt())
                .updatedAt(referral.getUpdatedAt())
                .status(referral.getReferralStatus())
                .enrollmentId(referral.getEnrollmentId())
                .participantId(participantId)
                .participantName(getOrNull(names.getParticipantNames(), participantId))
                .fromPillarId(referral.getFromPillarId())
                .fromPillarName(getOrNull(names.getPillarNames(), referral.getFromPillarId()))
                .toPillarId(referral.getToPillarId())
                .toPillarName(pillarName)
                .fromStageId(referral.getFromStageId())
                .fromStageName(getOrNull(names.getStageNames(), referral.getFromStageId()))
                .toProjectId(referral.getToProjectId())
                .toProjectName(getOrNull(names.getProjectNames(), referral.getToProjectId()))
                .toPartnerInstitutionId(referral.getToPartnerInstitutionId())
                .toPartnerInstitutionName(institutionName)
                .destinationName(referral.isExternal() ? institutionName : pillarName)
                .destinationLabel(referral.isExternal() ? "External" : "Internal")
                .triggerReason(referral.getTriggerReason())
                .notes(referral.getNotes())
                .clientId(referral.getClientId())
                .referredBy(toStaff(referral.getReferredBy(), names.getUserNames()))
                .referredAt(referral.getReferredAt())
                .respondedBy(toStaff(referral.getRespondedBy(), names.getUserNames()))
                .respondedAt(referral.getRespondedAt())
                .build();
    }

    /** The field app's referral, with its status names. */
    public FieldReferralResponseDto toFieldDto(final Referral referral, final ReferralNamesDto names) {
        return FieldReferralResponseDto.builder()
                .id(referral.getId())
                .clientId(referral.getClientId())
                .participantId(getOrNull(names.getParticipantIds(), referral.getEnrollmentId()))
                .fromPillarId(referral.getFromPillarId())
                .toPillarId(referral.getToPillarId())
                .reason(referral.getTriggerReason())
                .status(referral.getReferralStatus().getFieldName())
                .referredAt(referral.getReferredAt())
                .referredBy(toStaff(referral.getReferredBy(), names.getUserNames()))
                .respondedAt(referral.getRespondedAt())
                .respondedBy(toStaff(referral.getRespondedBy(), names.getUserNames()))
                .build();
    }

    public ReferralOriginDto toOriginDto(final LiveEnrollmentDto origin, final String participantName) {
        return new ReferralOriginDto(origin.id(), origin.pillarId(),
                new NamedItemDto(origin.participantId(), participantName), origin.entryCategory());
    }

    private static RecordedByDto toStaff(final Integer userId, final Map<Integer, String> userNames) {
        return userId == null ? null : new RecordedByDto(userId, userNames.get(userId));
    }
}
