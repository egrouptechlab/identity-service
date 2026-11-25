package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.service.DocumentCaptureService;
import com.egroup.creawmerl.platform.participants.dto.CreateParticipantDto;
import com.egroup.creawmerl.platform.participants.dto.FieldRegistrationDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.dto.RegisterParticipantDto;
import com.egroup.creawmerl.platform.participants.mapper.ParticipantMapper;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnroller;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Registers participants from the portal and from the field app with the same checks
 * ({@link ParticipantDetailsValidator}). Each registration is one transaction: the row, its
 * {@code creawId}, its documents (or its first enrolment) and their audit rows. Registering needs
 * {@code PARTICIPANT_WRITE} (the route checks it); enrolling straight away needs it for that pillar.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParticipantRegistrationService {

    /** The forms' {@code document_requirement} code for registration documents. */
    private static final String REGISTRATION_FORM = "REGISTRATION";
    /** {@code creawId} is {@code C-} followed by this plus the row id (portal contract, Participants). */
    private static final int CREAW_ID_BASE = 11_011_400;

    private final ParticipantRepository participantRepository;
    private final ParticipantDetailsValidator validator;
    private final ParticipantMapper participantMapper;
    private final ParticipantQueryService queryService;
    private final ParticipantFieldService fieldService;
    private final DocumentCaptureService documentCaptureService;
    private final ParticipantEnroller enroller;
    private final ParticipantAccess access;
    private final Clock clock;

    /**
     * Registers a participant from the portal, and enrols them when {@code enrolInPillarId} is set; 403
     * without {@code PARTICIPANT_WRITE} for that pillar, 422 when a domain check fails.
     */
    @Auditable
    @Transactional
    public ParticipantResponseDto registerParticipant(final CreateParticipantDto dto) {
        if (dto.getEnrolInPillarId() != null) {
            access.requireToEnrol(dto.getEnrolInPillarId());
        }
        Participant participant = participantMapper.toNewParticipant(dto, clock.instant());
        validateNewParticipant(participant);
        saveNewParticipant(participant);
        if (dto.getEnrolInPillarId() != null) {
            enroller.enrolFromRegistration(participant.getId(), dto.getEnrolInPillarId());
        }
        log.info("[PARTICIPANT][Register] participant registered from the portal: participantId={}, enrolInPillarId={}", participant.getId(), dto.getEnrolInPillarId());
        return queryService.toResponseDto(participant);
    }

    /**
     * Registers a participant from the field app with the documents the app uploaded. A request whose
     * {@code clientId} was already registered returns that participant and changes nothing. 422 without consent.
     */
    @Auditable
    @Transactional
    public FieldRegistrationDto registerFromField(final RegisterParticipantDto dto) {
        Optional<Participant> earlierRegistration = participantRepository.findBySyncRef(dto.getClientId().toString());
        if (earlierRegistration.isPresent()) {
            log.debug("[PARTICIPANT][Register] replayed field registration, returning the earlier one: participantId={}", earlierRegistration.get().getId());
            return new FieldRegistrationDto(fieldService.toFieldResponseDto(earlierRegistration.get()), false);
        }
        requireConsent(dto);
        Participant participant = participantMapper.toNewParticipant(dto);
        validateNewParticipant(participant);
        saveNewParticipant(participant);
        attachRegistrationDocuments(participant, dto);
        log.info("[PARTICIPANT][Register] participant registered from the field app: participantId={}", participant.getId());
        return new FieldRegistrationDto(fieldService.toFieldResponseDto(participant), true);
    }

    private static void requireConsent(final RegisterParticipantDto dto) {
        if (!Boolean.TRUE.equals(dto.getConsent().captured())) {
            throw ValidationException.field("consent.captured", "Capture the participant's consent before registering.");
        }
    }

    private void validateNewParticipant(final Participant participant) {
        validator.requireIdNumberMatchesType(participant);
        validator.requireActiveWard(participant);
        validator.resolveAgeBracket(participant);
        validator.requireIdNumberIsFree(participant);
    }

    /**
     * Inserts the row and gives it its {@code creawId}, which needs the new id. The update that sets it
     * skips the audit listener, so the registration keeps one audit row.
     */
    private void saveNewParticipant(final Participant participant) {
        participant.setRegisteredBy(CurrentUser.requireId());
        participantRepository.saveAndFlush(participant);
        String creawId = "C-" + (CREAW_ID_BASE + participant.getId());
        participantRepository.assignCreawId(participant.getId(), creawId);
        participant.setCreawId(creawId);
    }

    private void attachRegistrationDocuments(final Participant participant, final RegisterParticipantDto dto) {
        DocumentOwnerDto owner = new DocumentOwnerDto(DocumentOwnerType.PARTICIPANT, participant.getId(), participant.getId());
        documentCaptureService.attachFieldDocuments(owner, REGISTRATION_FORM, null, dto.getDocuments() == null ? List.of() : dto.getDocuments());
    }
}
