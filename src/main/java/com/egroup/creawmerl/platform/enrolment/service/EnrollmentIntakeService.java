package com.egroup.creawmerl.platform.enrolment.service;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.enrolment.dto.CreateEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.CreatePillarEnrollmentDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentAnswersDto;
import com.egroup.creawmerl.platform.enrolment.dto.EnrollmentResultDto;
import com.egroup.creawmerl.platform.enrolment.dto.PillarEnrollmentResponseDto;
import com.egroup.creawmerl.platform.enrolment.mapper.EnrollmentMapper;
import com.egroup.creawmerl.platform.enrolment.model.Enrollment;
import com.egroup.creawmerl.platform.enrolment.model.EnrollmentStatus;
import com.egroup.creawmerl.platform.enrolment.model.SourceChannel;
import com.egroup.creawmerl.platform.enrolment.repository.EnrollmentRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantDirectoryService;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnroller;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Enrols participants (and, on the portal, WROs) in a pillar, from the field app, the portal register, a
 * portal registration ({@link ParticipantEnroller}) and an accepted referral. Each enrolment is one transaction: the row with the
 * pillar's first status and step 1 of its pipeline, the step-1 {@code ADVANCE} event, the documents, the
 * pillar module's part (VAWG's service paths) and their audit rows. One enrolment per participant and pillar.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EnrollmentIntakeService implements ParticipantEnroller {

    /** The forms' {@code document_requirement} code for enrolment documents. */
    private static final String ENROLMENT_FORM = "ENROLMENT";

    private final EnrollmentRepository enrollmentRepository;
    private final StageEngine stageEngine;
    private final PillarEnrollmentExtensions extensions;
    private final EnrollmentAccess access;
    private final EnrollmentFieldQueryService fieldQueryService;
    private final PillarEnrollmentQueryService pillarQueryService;
    private final ParticipantDirectoryService participantDirectory;
    private final PillarService pillarService;
    private final DocumentCaptureService documentCaptureService;
    private final EnrollmentMapper enrollmentMapper;
    private final Clock clock;

    /**
     * Enrols a participant from the field app with the documents the app uploaded. A request whose
     * {@code clientId} was already enrolled returns that enrolment and changes nothing; 404 for an
     * unknown participant, 403 without {@code PARTICIPANT_WRITE} for the body's pillar, 422 {@code ALREADY_ENROLLED}.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public EnrollmentResultDto enrolFromField(final int participantId, final CreateEnrollmentDto dto) {
        requireActivePillar(dto.getPillarId(), "pillarId");
        access.requireToEnrol(dto.getPillarId());
        requireAnswersForPillar(dto.getPillarId(), dto.getAnswers());
        Optional<Enrollment> earlier = enrollmentRepository.findByClientId(dto.getClientId().toString());
        if (earlier.isPresent()) {
            log.debug("[ENROLMENT][Create] replayed field enrolment, returning the earlier one: enrollmentId={}", earlier.get().getId());
            return new EnrollmentResultDto(fieldQueryService.toResponseDto(requireSameParticipant(earlier.get(), participantId)), false);
        }
        if (!participantDirectory.isLiveParticipant(participantId)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        requireNotEnrolled(participantId, dto.getPillarId());
        Enrollment enrollment = enrollmentMapper.toNewEnrollment(participantId, dto);
        saveNewEnrollment(enrollment, SourceChannel.MOBILE, enrollment.getClientId());
        attachEnrolmentDocuments(enrollment, dto);
        return new EnrollmentResultDto(fieldQueryService.toResponseDto(enrollment), true);
    }

    /**
     * Enrols a participant or an organisation from the pillar's register on the portal under global
     * {@code WRITE}; 422 when both or neither are named, when either is unknown, or
     * {@code ALREADY_ENROLLED}.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public PillarEnrollmentResponseDto enrolInPillar(final String pillar, final CreatePillarEnrollmentDto dto) {
        int pillarId = access.requirePillar(pillar);
        requireAnswersForPillar(pillarId, dto.getAnswers());
        requireOneEnrollee(dto);
        if (dto.getParticipantId() != null) {
            requireLiveParticipant(dto.getParticipantId());
            requireNotEnrolled(dto.getParticipantId(), pillarId);
        } else {
            requireLiveOrganisation(dto.getOrganisationId());
            requireOrganisationNotEnrolled(dto.getOrganisationId(), pillarId);
        }
        Enrollment enrollment = enrollmentMapper.toNewEnrollment(pillarId, dto, clock.instant());
        saveNewEnrollment(enrollment, SourceChannel.PORTAL, null);
        return pillarQueryService.toPillarResponseDto(enrollment);
    }

    /** Enrols a participant registered on the portal after validating the target pillar is active. */
    @Override
    public void enrolFromRegistration(final int participantId, final int pillarId) {
        requireActivePillar(pillarId, "enrolInPillarId");
        requireNotEnrolled(participantId, pillarId);
        saveNewEnrollment(enrollmentMapper.toPortalEnrollment(participantId, pillarId, EnrollmentMapper.INTAKE, clock.instant()),
                SourceChannel.PORTAL, null);
    }

    /**
     * Enrols the participant of an accepted internal referral in its destination pillar, unless they already
     * have an enrolment there; runs in the referral's transaction under its global {@code UPDATE} gate.
     */
    public void enrolFromReferral(final int participantId, final int pillarId) {
        if (enrollmentRepository.findByParticipantIdAndPillarId(participantId, pillarId).isPresent()) return;
        saveNewEnrollment(enrollmentMapper.toPortalEnrollment(participantId, pillarId, EnrollmentMapper.REFERRAL_INTAKE, clock.instant()),
                SourceChannel.PORTAL, null);
    }

    /** Saves a new enrolment on step 1 with the pillar's first status, records reaching step 1, and tells the pillar's module. */
    private void saveNewEnrollment(final Enrollment enrollment, final SourceChannel channel, final String localRef) {
        enrollment.setEnrolledBy(CurrentUser.requireId());
        enrollment.setEnrollmentStatus(EnrollmentStatus.firstFor(pillarService.findCodesById().get(enrollment.getPillarId())).orElse(null));
        stageEngine.placeOnFirstStage(enrollment);
        enrollmentRepository.saveAndFlush(enrollment);
        stageEngine.recordFirstAdvance(enrollment, channel, localRef);
        extensions.forPillar(enrollment.getPillarId()).onEnrolled(enrollment.getId(), enrollment.getAnswers(), enrollment.getEnrolledAt());
        log.info("[ENROLMENT][Create] participant enrolled: enrollmentId={}, participantId={}, organisationId={}, pillarId={}, channel={}, status={}, stageId={}", enrollment.getId(), enrollment.getParticipantId(), enrollment.getOrganisationId(), enrollment.getPillarId(), channel, enrollment.getEnrollmentStatus(), enrollment.getCurrentStageId());
    }

    private void attachEnrolmentDocuments(final Enrollment enrollment, final CreateEnrollmentDto dto) {
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.PARTICIPANT, enrollment.getParticipantId(), enrollment.getParticipantId());
        documentCaptureService.attachFieldDocuments(owner, ENROLMENT_FORM, enrollment.getPillarId(),
                dto.getDocuments() == null ? List.of() : dto.getDocuments());
    }

    /** 422 {@code ALREADY_ENROLLED} when the participant has an enrolment in the pillar; a removed one still holds the unique key. */
    private void requireNotEnrolled(final int participantId, final int pillarId) {
        if (enrollmentRepository.findByParticipantIdAndPillarId(participantId, pillarId).isPresent()) {
            throw alreadyEnrolled();
        }
    }

    private void requireOrganisationNotEnrolled(final int organisationId, final int pillarId) {
        if (enrollmentRepository.existsByOrganisationIdAndPillarIdAndDeletedFalse(organisationId, pillarId)) {
            throw alreadyEnrolled();
        }
    }

    private static ValidationException alreadyEnrolled() {
        return new ValidationException(ErrorCode.ALREADY_ENROLLED, "Already enrolled in this programme.", List.of());
    }

    /** A replayed {@code clientId} must be the same participant's enrolment; another's → 422. */
    private static Enrollment requireSameParticipant(final Enrollment earlier, final int participantId) {
        if (!Integer.valueOf(participantId).equals(earlier.getParticipantId())) {
            throw ValidationException.duplicate("clientId", "This clientId was already used for another enrolment.");
        }
        return earlier;
    }

    private static void requireOneEnrollee(final CreatePillarEnrollmentDto dto) {
        if ((dto.getParticipantId() == null) == (dto.getOrganisationId() == null)) {
            throw ValidationException.field("participantId", "Choose a participant or an organisation, not both.");
        }
    }

    private void requireLiveParticipant(final int participantId) {
        if (!participantDirectory.isLiveParticipant(participantId)) {
            throw ValidationException.field("participantId", "Choose a registered participant.");
        }
    }

    private void requireLiveOrganisation(final int organisationId) {
        if (!participantDirectory.isLiveOrganisation(organisationId)) {
            throw ValidationException.field("organisationId", "Choose a registered organisation.");
        }
    }

    private void requireActivePillar(final int pillarId, final String field) {
        if (!pillarService.isActive(pillarId)) {
            throw ValidationException.field(field, "Choose an active programme.");
        }
    }

    private void requireAnswersForPillar(final int pillarId, final EnrollmentAnswersDto answers) {
        if (answers == null || "VAWG".equals(pillarService.findCodesById().get(pillarId))) return;
        if (answers.getViolenceTypes() != null) {
            throw ValidationException.field("answers.violenceTypes", "Violence types apply only to a VAWG enrolment.");
        }
        if (answers.getServicePaths() != null) {
            throw ValidationException.field("answers.servicePaths", "Service paths apply only to a VAWG enrolment.");
        }
    }
}
