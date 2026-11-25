package com.egroup.creawmerl.platform.referrals.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.enrolment.service.EnrollmentIntakeService;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.referrals.dto.ReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.dto.RespondToReferralDto;
import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import com.egroup.creawmerl.platform.referrals.repository.ReferralRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Answers a {@code NEW} referral, on the portal only: the receiving pillar accepts or declines it, and
 * the sending pillar may withdraw it, each with {@code PARTICIPANT_WRITE} for its own pillar. Accepting
 * an internal referral also enrols the participant in the receiving pillar.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralResponseService {

    private final ReferralRepository referralRepository;
    private final ReferralQueryService queryService;
    private final ReferralAccess access;
    private final LiveEnrollmentService liveEnrollments;
    private final EnrollmentIntakeService intakeService;
    private final Clock clock;

    /** Accepts the referral; an internal one enrols the participant in the to-pillar ({@code Referral intake}) unless already enrolled. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ReferralResponseDto acceptReferral(final int referralId, final RespondToReferralDto dto) {
        Referral referral = queryService.findReferral(referralId);
        access.requireToChange(referral, PermissionCode.PARTICIPANT_WRITE, referral.getToPillarId());
        answer(referral, ReferralStatus.ACCEPTED, dto);
        if (!referral.isExternal()) {
            Integer participantId = liveEnrollments.findParticipantIds(List.of(referral.getEnrollmentId())).get(referral.getEnrollmentId());
            if (participantId == null) {
                log.error("[REFERRAL][Respond] pending referral points to an enrolment that is no longer live: referralId={}, enrollmentId={}",
                        referralId, referral.getEnrollmentId());
                throw ValidationException.field("referralId", "The participant's enrolment in the referring pillar no longer exists.");
            }
            intakeService.enrolFromReferral(participantId, referral.getToPillarId());
        }
        return queryService.toResponseDto(referral);
    }

    /** Declines the referral. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ReferralResponseDto declineReferral(final int referralId, final RespondToReferralDto dto) {
        Referral referral = queryService.findReferral(referralId);
        access.requireToChange(referral, PermissionCode.PARTICIPANT_WRITE, referral.getToPillarId());
        answer(referral, ReferralStatus.DECLINED, dto);
        return queryService.toResponseDto(referral);
    }

    /** Withdraws the referral, from the sending pillar. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ReferralResponseDto withdrawReferral(final int referralId, final RespondToReferralDto dto) {
        Referral referral = queryService.findReferral(referralId);
        access.requireToChange(referral, PermissionCode.PARTICIPANT_WRITE, referral.getFromPillarId());
        answer(referral, ReferralStatus.WITHDRAWN, dto);
        return queryService.toResponseDto(referral);
    }

    /** Moves a {@code NEW} referral to {@code status}, records who answered and when, and saves it; 422 once answered. */
    private void answer(final Referral referral, final ReferralStatus status, final RespondToReferralDto dto) {
        if (!referral.isPending()) {
            throw ValidationException.field("status", UserMessages.REFERRAL_ANSWERED);
        }
        referral.setReferralStatus(status);
        referral.setRespondedBy(CurrentUser.requireId());
        referral.setRespondedAt(clock.instant());
        if (dto != null && dto.notes() != null) {
            referral.setNotes(trimToNull(dto.notes()));
        }
        referralRepository.saveAndFlush(referral);
        log.info("[REFERRAL][Respond] referral answered: referralId={}, status={}, fromPillarId={}, toPillarId={}", referral.getId(), status, referral.getFromPillarId(), referral.getToPillarId());
    }
}
