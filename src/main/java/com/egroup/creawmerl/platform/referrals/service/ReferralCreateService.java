package com.egroup.creawmerl.platform.referrals.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.enrolment.dto.LiveEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.service.LiveEnrollmentService;
import com.egroup.creawmerl.platform.people.service.PartnerInstitutionService;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.projects.service.ProjectService;
import com.egroup.creawmerl.platform.referrals.dto.CreateFieldReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.CreateReferralDto;
import com.egroup.creawmerl.platform.referrals.dto.FieldReferralResultDto;
import com.egroup.creawmerl.platform.referrals.dto.ReferralResponseDto;
import com.egroup.creawmerl.platform.referrals.mapper.ReferralMapper;
import com.egroup.creawmerl.platform.referrals.model.Referral;
import com.egroup.creawmerl.platform.referrals.model.ReferralStatus;
import com.egroup.creawmerl.platform.referrals.repository.ReferralRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Creates referrals for both clients with the same rules (portal contract, Referrals; mobile contract,
 * Referrals): the origin is the participant's live enrolment in the from-pillar, the destination another
 * pillar, exactly one destination (a project of that pillar, by default its oldest active one, or an active
 * partner institution), and no other pending referral of the participant. Needs {@code PARTICIPANT_WRITE}
 * for the from-pillar (403). Each create is one transaction with its audit row.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralCreateService {

    private final ReferralRepository referralRepository;
    private final ReferralQueryService queryService;
    private final ReferralAccess access;
    private final LiveEnrollmentService liveEnrollments;
    private final PillarService pillarService;
    private final ProjectService projectService;
    private final PartnerInstitutionService partnerInstitutionService;
    private final ReferralMapper referralMapper;
    private final Clock clock;

    /** Refers from the portal, internally or to a partner institution; 422 when a rule fails, {@code REFERRAL_ACTIVE} for a pending one. */
    @Auditable
    @Transactional
    public ReferralResponseDto createReferral(final CreateReferralDto dto) {
        access.requireToRefer(dto.getFromPillarId());
        requireOtherActivePillar(dto.getFromPillarId(), dto.getToPillarId());
        LiveEnrollmentDto origin = liveEnrollments.findLiveEnrollment(dto.getEnrollmentId())
                .filter(found -> found.pillarId().equals(dto.getFromPillarId()) && found.participantId() != null)
                .orElseThrow(() -> ValidationException.field("enrollmentId", "Choose a participant enrolled in the pillar referred from."));
        Integer toProjectId = resolveDestination(dto);
        requireNoPendingReferral(origin.participantId());
        Referral referral = referralMapper.toNewReferral(dto, origin, toProjectId, clock.instant());
        saveNewReferral(referral);
        return queryService.toResponseDto(referral);
    }

    /**
     * Refers from the field app, always internally. A request whose {@code clientId} was already used returns
     * that referral and changes nothing. 422 {@code NOT_ENROLLED} without an enrolment in the from-pillar.
     */
    @Auditable
    @Transactional
    public FieldReferralResultDto createFromField(final CreateFieldReferralDto dto) {
        Optional<Referral> earlier = referralRepository.findByClientId(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[REFERRAL][Create] replayed field referral, returning the earlier one: referralId={}", earlier.get().getId());
            return new FieldReferralResultDto(queryService.toFieldDto(requireSameParticipant(earlier.get(), dto.getParticipantId())), false);
        }
        access.requireToRefer(dto.getFromPillarId());
        requireOtherActivePillar(dto.getFromPillarId(), dto.getToPillarId());
        LiveEnrollmentDto origin = liveEnrollments.findLiveEnrollment(dto.getParticipantId(), dto.getFromPillarId())
                .orElseThrow(() -> new ValidationException(ErrorCode.NOT_ENROLLED, "This participant isn't enrolled in the pillar referred from.", List.of()));
        int toProjectId = findDefaultProject(dto.getToPillarId());
        requireNoPendingReferral(origin.participantId());
        Referral referral = referralMapper.toNewReferral(dto, origin, toProjectId);
        saveNewReferral(referral);
        return new FieldReferralResultDto(queryService.toFieldDto(referral), true);
    }

    private void saveNewReferral(final Referral referral) {
        referral.setReferredBy(CurrentUser.requireId());
        referralRepository.saveAndFlush(referral);
        log.info("[REFERRAL][Create] referral created: referralId={}, enrollmentId={}, fromPillarId={}, toPillarId={}, toProjectId={}, external={}", referral.getId(), referral.getEnrollmentId(), referral.getFromPillarId(), referral.getToPillarId(), referral.getToProjectId(), referral.isExternal());
    }

    /** The project an internal referral goes to, or {@code null} for an external one; 422 for both, or an inactive destination. */
    private Integer resolveDestination(final CreateReferralDto dto) {
        if (dto.getToPartnerInstitutionId() == null) {
            return dto.getToProjectId() == null ? findDefaultProject(dto.getToPillarId()) : requireProjectOf(dto.getToProjectId(), dto.getToPillarId());
        }
        if (dto.getToProjectId() != null) {
            throw ValidationException.field("toPartnerInstitutionId", "Refer to a project or a partner institution, not both.");
        }
        if (!partnerInstitutionService.isActive(dto.getToPartnerInstitutionId())) {
            throw ValidationException.field("toPartnerInstitutionId", "Choose an active partner institution.");
        }
        return null;
    }

    private int requireProjectOf(final int projectId, final int pillarId) {
        if (!projectService.isActiveProjectOf(projectId, pillarId)) {
            throw ValidationException.field("toProjectId", "Choose an active project of the destination pillar.");
        }
        return projectId;
    }

    private int findDefaultProject(final int pillarId) {
        return projectService.findDefaultProjectId(pillarId).orElseThrow(() -> {
            log.warn("[REFERRAL][Create] destination pillar has no active project to receive referrals: pillarId={}", pillarId);
            return ValidationException.field("toPillarId", "The destination pillar has no active project.");
        });
    }

    /** 422 for a referral within one pillar, or to a pillar that isn't active. */
    private void requireOtherActivePillar(final int fromPillarId, final int toPillarId) {
        if (fromPillarId == toPillarId) {
            throw ValidationException.field("toPillarId", "Refer to another pillar.");
        }
        if (!pillarService.isActive(toPillarId)) {
            throw ValidationException.field("toPillarId", "Choose an active pillar.");
        }
    }

    /** 422 {@code REFERRAL_ACTIVE} while one of the participant's enrolments has a {@code NEW} referral. */
    private void requireNoPendingReferral(final int participantId) {
        if (referralRepository.existsByEnrollmentIdInAndStatusAndDeletedFalse(liveEnrollments.findEnrollmentIdsOf(List.of(participantId)),
                ReferralStatus.NEW.name())) {
            throw new ValidationException(ErrorCode.REFERRAL_ACTIVE, "This participant already has a pending referral.", List.of());
        }
    }

    /** A replayed {@code clientId} must be the same participant's referral; another's → 422. */
    private Referral requireSameParticipant(final Referral earlier, final int participantId) {
        Integer earlierParticipant = liveEnrollments.findParticipantIds(List.of(earlier.getEnrollmentId())).get(earlier.getEnrollmentId());
        if (!Integer.valueOf(participantId).equals(earlierParticipant)) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another referral.");
        }
        return earlier;
    }
}
