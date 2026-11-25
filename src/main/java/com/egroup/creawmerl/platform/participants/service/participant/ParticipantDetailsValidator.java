package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.model.AgeBracket;
import com.egroup.creawmerl.platform.participants.model.IdType;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Checks a participant's details before they are saved, for registrations from both channels and for
 * corrections. Each check fails with a 422 naming the field.
 */
@Component
@RequiredArgsConstructor
class ParticipantDetailsValidator {

    private final ParticipantRepository participantRepository;
    private final LocationService locationService;
    private final Clock clock;

    /** 422 unless the ID number fits its type: {@code NO_ID} (or no type) takes no number, every other type needs one. */
    void requireIdNumberMatchesType(final Participant participant) {
        boolean hasNumber = participant.getIdNumber() != null;
        IdType type = participant.getIdNumberType();
        if (hasNumber && (type == null || type == IdType.NO_ID)) {
            throw ValidationException.field("idNumber", "Choose the type of ID this number comes from.");
        }
        if (!hasNumber && type != null && type != IdType.NO_ID) {
            throw ValidationException.field("idNumber", "Enter the ID number.");
        }
    }

    /**
     * 422 {@code DUPLICATE} when another live participant has the same ID number, ignoring case. The column
     * has only a plain index, so this check is the only guard.
     */
    void requireIdNumberIsFree(final Participant participant) {
        int ownId = participant.getId() == null ? 0 : participant.getId();
        if (participant.getIdNumber() != null
                && participantRepository.existsByIdNumberIgnoreCaseAndDeletedFalseAndIdNot(participant.getIdNumber(), ownId)) {
            throw ValidationException.duplicate("idNumber", UserMessages.ID_NUMBER_TAKEN);
        }
    }

    /**
     * Sets the age bracket from the date of birth when there is one. A bracket that was sent must agree with
     * the date; without a date, the sent bracket is kept.
     */
    void resolveAgeBracket(final Participant participant) {
        if (participant.getDateOfBirth() == null) {
            return;
        }
        AgeBracket fromDateOfBirth = AgeBracket.of(participant.getDateOfBirth(), LocalDate.now(clock));
        if (participant.getAgeBracket() != null && participant.getAgeBracket() != fromDateOfBirth) {
            throw ValidationException.field("ageBracket", "The age bracket doesn't match the date of birth.");
        }
        participant.setAgeBracket(fromDateOfBirth);
    }

    /** 422 unless the participant's ward is unset or active. */
    void requireActiveWard(final Participant participant) {
        if (participant.getWardId() != null && !locationService.isWardActive(participant.getWardId())) {
            throw ValidationException.field("wardId", "Choose an active ward.");
        }
    }
}
