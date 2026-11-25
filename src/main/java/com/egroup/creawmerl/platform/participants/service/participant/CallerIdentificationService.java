package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.CallerMatch;
import com.egroup.creawmerl.platform.participants.dto.CallerMatchDto;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Who is calling the participant channels (USSD, later WhatsApp), from the calling phone or an ID number. Only
 * the match and the participant id leave this module: never names, ID numbers or dates of birth.
 *
 * <ul>
 *     <li>Only active, undeleted participants count.</li>
 *     <li>A participant under the minimum age is never identified, and one whose age isn't known well enough
 *     isn't either: their date of birth on today's Nairobi date, otherwise an age bracket wholly at or above
 *     the age. Children on a shared phone stay anonymous.</li>
 *     <li>A phone shared by several participants is {@link CallerMatch#SEVERAL} whatever their ages, so a
 *     child on it is never routed to an adult's record.</li>
 *     <li>An ID number is compared with spaces removed and in upper case; {@code C-<digits>} is a CREAW number.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CallerIdentificationService {

    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final Pattern CREAW_NUMBER = Pattern.compile("C-\\d+");
    private static final int PHONE_SUFFIX_DIGITS = 4;

    private final ParticipantRepository participantRepository;
    private final LocationService locationService;
    private final Clock clock;

    /** The participants on the calling phone: {@code ONE} only when exactly one, and old enough. */
    public CallerMatchDto byPhone(final String phone, final int minimumAge) {
        String callingPhone = ParticipantFieldService.normalisePhone(phone);
        if (callingPhone == null) return CallerMatchDto.NONE;
        List<Participant> onPhone = participantRepository
                .findByPhoneNumberEndingWithAndDeletedFalse(callingPhone.substring(callingPhone.length() - PHONE_SUFFIX_DIGITS)).stream()
                .filter(Participant::isActive)
                .filter(candidate -> callingPhone.equals(ParticipantFieldService.normalisePhone(candidate.getPhoneNumber())))
                .toList();
        if (onPhone.size() > 1) return new CallerMatchDto(CallerMatch.SEVERAL, null, false);
        return onPhone.size() == 1 && isOldEnough(onPhone.getFirst(), minimumAge)
                ? new CallerMatchDto(CallerMatch.ONE, onPhone.getFirst().getId(), true)
                : CallerMatchDto.NONE;
    }

    /** The one participant, old enough, with this ID or CREAW number; {@code NONE} for anything else. */
    public CallerMatchDto byIdNumber(final String idNumber, final String callingPhone, final int minimumAge) {
        String normalised = idNumber.replace(" ", "").toUpperCase(Locale.ROOT);
        List<Participant> matches = (CREAW_NUMBER.matcher(normalised).matches()
                ? participantRepository.findByCreawIdIgnoreCaseAndDeletedFalse(normalised)
                : participantRepository.findByNormalisedIdNumber(normalised)).stream()
                .filter(Participant::isActive)
                .toList();
        if (matches.size() != 1 || !isOldEnough(matches.getFirst(), minimumAge)) return CallerMatchDto.NONE;
        Participant participant = matches.getFirst();
        String ownPhone = ParticipantFieldService.normalisePhone(participant.getPhoneNumber());
        return new CallerMatchDto(CallerMatch.ONE, participant.getId(),
                ownPhone != null && ownPhone.equals(ParticipantFieldService.normalisePhone(callingPhone)));
    }

    /** The county of the participant's ward, to put first when they pick a facility. */
    public Optional<Integer> findCountyId(final int participantId) {
        return participantRepository.findById(participantId)
                .map(Participant::getWardId)
                .map(wardId -> locationService.findWardPlaces(List.of(wardId)).get(wardId))
                .map(WardPlaceDto::countyId);
    }

    private boolean isOldEnough(final Participant participant, final int minimumAge) {
        if (participant.getDateOfBirth() != null) {
            LocalDate today = LocalDate.now(clock.withZone(NAIROBI));
            return Period.between(participant.getDateOfBirth(), today).getYears() >= minimumAge;
        }
        return participant.getAgeBracket() != null && participant.getAgeBracket().getMinAge() >= minimumAge;
    }
}
