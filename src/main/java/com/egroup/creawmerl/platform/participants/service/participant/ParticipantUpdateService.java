package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.participants.dto.ParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateParticipantDto;
import com.egroup.creawmerl.platform.participants.mapper.ParticipantMapper;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Corrects a participant on the portal. It needs {@code PARTICIPANT_UPDATE} for one of the participant's
 * pillars (any pillar before they are enrolled); the registration checks apply again.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParticipantUpdateService {

    private final ParticipantRepository participantRepository;
    private final ParticipantDetailsValidator validator;
    private final ParticipantMapper participantMapper;
    private final ParticipantQueryService queryService;
    private final ParticipantAccess access;

    /** Applies the fields sent; 404 when missing, deleted or not visible to the caller, 403 or 422 as above. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ParticipantResponseDto updateParticipant(final int participantId, final UpdateParticipantDto dto) {
        Participant participant = queryService.findLiveParticipant(participantId);
        access.requireEditable(access.findLiveEnrolments(participantId));

        participantMapper.applyEverydayChanges(participant, dto);
        if (dto.hasIdentityChange()) {
            applyIdentityChanges(participant, dto);
        }
        participantRepository.saveAndFlush(participant);
        log.info("[PARTICIPANT][Update] participant updated: participantId={}, identityChanged={}", participantId, dto.hasIdentityChange());
        return queryService.toResponseDto(participant);
    }

    private void applyIdentityChanges(final Participant participant, final UpdateParticipantDto dto) {
        participantMapper.applyIdentityChanges(participant, dto);
        if (dto.getAgeBracket() != null || dto.getDateOfBirth() != null) {
            participant.setAgeBracket(dto.getAgeBracket());
            validator.resolveAgeBracket(participant);
        }
        if (dto.getWardId() != null) {
            validator.requireActiveWard(participant);
        }
        validator.requireIdNumberMatchesType(participant);
        validator.requireIdNumberIsFree(participant);
    }
}
