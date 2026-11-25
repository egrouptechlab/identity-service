package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.participants.dto.DuplicateMatchDto;
import com.egroup.creawmerl.platform.participants.dto.DuplicateMatchDto.MatchedOn;
import com.egroup.creawmerl.platform.participants.dto.FieldParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.FieldParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantSummaryDto;
import com.egroup.creawmerl.platform.participants.mapper.ParticipantMapper;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnrolments;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The field app's participant reads (mobile contract, Participants). Search and duplicate checks look
 * across the whole organisation, so nobody is registered twice, but return only summaries: no pillar,
 * stage or enrolment, and the same answer whether or not a match is a VAWG survivor; a summary's last
 * activity counts only the pillars the caller may read. Reading one participant follows the portal's
 * visibility ({@link ParticipantAccess}).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ParticipantFieldService {

    /** The shortest identifier a duplicate check accepts, so it can't be used to list everyone. */
    private static final int MIN_IDENTIFIER_LENGTH = 4;
    /** Kenyan numbers compare by their last nine digits, whatever the prefix ({@code +254}, {@code 254} or {@code 0}). */
    private static final int PHONE_DIGITS = 9;
    /** Stands in for "nobody" in a {@code not in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_IDS = Set.of(0);

    private final ParticipantRepository participantRepository;
    private final ParticipantAccess access;
    private final ParticipantEnrolments enrolments;
    private final PillarService pillarService;
    private final ParticipantMapper participantMapper;

    /**
     * A page of summaries matching the search, organisation-wide. With {@code notEnrolledIn}, participants
     * already enrolled in that pillar are left out; an unknown pillar → 404.
     */
    public PaginatedResponseDto<ParticipantSummaryDto> searchParticipants(final FieldParticipantFiltersDto filters) {
        PillarScope scope = access.findViewScope();
        Collection<Integer> excludedIds = filters.getNotEnrolledIn() == null ? NO_IDS : findEnrolledIn(filters.getNotEnrolledIn());
        Page<Participant> page = participantRepository.search(filters.searchPattern(), excludedIds, filters.toPageable());
        Map<Integer, List<ParticipantEnrolmentDto>> enrolmentsByParticipant = findEnrolments(page.getContent());
        return PaginatedResponseDto.from(page, participant -> toSummaryDto(participant, scope, enrolmentsByParticipant));
    }

    /**
     * Participants who may be the person being registered: the exact CREAW ID, the exact ID number ignoring
     * case, or the same phone after normalising its prefix. Empty when none; 422 for fewer than four characters.
     */
    public List<DuplicateMatchDto> findDuplicates(final String identifier) {
        PillarScope scope = access.findViewScope();
        String trimmed = identifier == null ? "" : identifier.trim();
        if (trimmed.length() < MIN_IDENTIFIER_LENGTH) {
            throw ValidationException.field("identifier", "Enter at least 4 characters.");
        }
        Map<Participant, MatchedOn> matches = findMatches(trimmed);
        Map<Integer, List<ParticipantEnrolmentDto>> enrolmentsByParticipant = findEnrolments(matches.keySet());
        return matches.entrySet().stream()
                .map(match -> participantMapper.toDuplicateMatchDto(toSummaryDto(match.getKey(), scope, enrolmentsByParticipant), match.getValue()))
                .toList();
    }

    /** One participant with their readable enrolments; 404 as on the portal. */
    public FieldParticipantResponseDto getParticipant(final int participantId) {
        Participant participant = participantRepository.findById(participantId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        access.requireVisible(access.findLiveEnrolments(participantId));
        return toFieldResponseDto(participant);
    }

    /**
     * Summaries of these participants by id, as a search returns them, for the enrolments that show who is
     * enrolled. Deleted participants are left out; no permission is checked here.
     */
    public Map<Integer, ParticipantSummaryDto> findSummaries(final Collection<Integer> participantIds) {
        if (participantIds.isEmpty()) return Map.of();
        List<Participant> participants = participantRepository.findByIdInAndDeletedFalse(participantIds);
        Map<Integer, List<ParticipantEnrolmentDto>> enrolmentsByParticipant = findEnrolments(participants);
        PillarScope scope = access.findViewScope();
        return participants.stream().collect(Collectors.toMap(Participant::getId,
                participant -> toSummaryDto(participant, scope, enrolmentsByParticipant)));
    }

    /** The participant as the field app reads them, with the enrolments the caller may read; also what a registration returns. */
    FieldParticipantResponseDto toFieldResponseDto(final Participant participant) {
        List<ParticipantEnrolmentDto> visible = ParticipantAccess.visibleEnrolments(access.findViewScope(),
                access.findLiveEnrolments(participant.getId()));
        return participantMapper.toFieldResponseDto(participant, lastActivityAt(participant, visible), visible);
    }

    /** Every match, each participant once, with the first identifier that matched them. */
    private Map<Participant, MatchedOn> findMatches(final String identifier) {
        Map<Participant, MatchedOn> matches = new LinkedHashMap<>();
        participantRepository.findByCreawIdIgnoreCaseAndDeletedFalse(identifier).forEach(found -> matches.putIfAbsent(found, MatchedOn.CREAW_ID));
        participantRepository.findByIdNumberIgnoreCaseAndDeletedFalse(identifier).forEach(found -> matches.putIfAbsent(found, MatchedOn.ID_NUMBER));
        findPhoneMatches(identifier).forEach(found -> matches.putIfAbsent(found, MatchedOn.PHONE));
        return matches;
    }

    /** Participants whose phone is the same number as {@code identifier}, once both are normalised. */
    private List<Participant> findPhoneMatches(final String identifier) {
        String phone = normalisePhone(identifier);
        if (phone == null) {
            return List.of();
        }
        String lastFourDigits = phone.substring(phone.length() - MIN_IDENTIFIER_LENGTH);
        return participantRepository.findByPhoneNumberEndingWithAndDeletedFalse(lastFourDigits).stream()
                .filter(candidate -> phone.equals(normalisePhone(candidate.getPhoneNumber())))
                .toList();
    }

    /** The ids of participants enrolled in the pillar named by code or id; 404 for an unknown pillar. */
    private Set<Integer> findEnrolledIn(final String pillar) {
        int pillarId = pillarService.findActivePillarId(pillar).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        Set<Integer> enrolled = enrolments.findParticipantsEnrolledIn(pillarId);
        return enrolled.isEmpty() ? NO_IDS : enrolled;
    }

    private Map<Integer, List<ParticipantEnrolmentDto>> findEnrolments(final Collection<Participant> participants) {
        return enrolments.findLiveEnrolments(participants.stream().map(Participant::getId).toList());
    }

    private ParticipantSummaryDto toSummaryDto(final Participant participant, final PillarScope scope,
                                               final Map<Integer, List<ParticipantEnrolmentDto>> enrolmentsByParticipant) {
        List<ParticipantEnrolmentDto> visible = ParticipantAccess.visibleEnrolments(scope,
                enrolmentsByParticipant.getOrDefault(participant.getId(), List.of()));
        return participantMapper.toSummaryDto(participant, lastActivityAt(participant, visible));
    }

    /** The latest activity among the visible enrolments, otherwise when the participant was registered. */
    private static Instant lastActivityAt(final Participant participant, final List<ParticipantEnrolmentDto> visible) {
        return visible.stream().map(ParticipantEnrolmentDto::getLastActivityAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(participant.getRegisteredAt());
    }

    /** The last nine digits of a Kenyan phone number, or {@code null} when it has fewer than nine digits. */
    static String normalisePhone(final String phone) {
        if (phone == null) {
            return null;
        }
        String digits = phone.replaceAll("\\D", "");
        return digits.length() < PHONE_DIGITS ? null : digits.substring(digits.length() - PHONE_DIGITS);
    }
}
