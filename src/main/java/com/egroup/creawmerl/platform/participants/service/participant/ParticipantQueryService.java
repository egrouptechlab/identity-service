package com.egroup.creawmerl.platform.participants.service.participant;

import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.ParticipantEnrolmentDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantPageResponseDto;
import com.egroup.creawmerl.platform.participants.dto.ParticipantResponseDto;
import com.egroup.creawmerl.platform.participants.mapper.ParticipantMapper;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import com.egroup.creawmerl.platform.participants.service.ParticipantEnrolments;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarScope;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.egroup.creawmerl.platform.participants.service.participant.ParticipantRegistrySpecifications.FACETS;
import static com.egroup.creawmerl.platform.participants.service.participant.ParticipantRegistrySpecifications.STATUS_FACET;
import static com.egroup.creawmerl.platform.participants.service.participant.ParticipantRegistrySpecifications.havingFacetValue;
import static com.egroup.creawmerl.platform.participants.service.participant.ParticipantRegistrySpecifications.matchingFilters;

/**
 * The portal's participant registry: the list with its facet counts, and one participant. A participant
 * enrolled only in pillars the caller can't read is left out of the list and is a 404 on its own, and only
 * the enrolments in readable pillars are shown ({@link ParticipantAccess}).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ParticipantQueryService {

    private static final List<String> FLAG_VALUES = List.of("true", "false");

    private final ParticipantRepository participantRepository;
    private final ParticipantAccess access;
    private final ParticipantEnrolments enrolments;
    private final LocationService locationService;
    private final PillarService pillarService;
    private final ParticipantMapper participantMapper;

    /** A page of the participants the caller may see, filtered, with the facet counts asked for. 422 for an unknown facet. */
    public ParticipantPageResponseDto listParticipants(final ParticipantFiltersDto filters) {
        PillarScope scope = access.findViewScope();
        List<String> facets = parseFacets(filters.getFacet());
        Set<Integer> hiddenIds = access.findHiddenIds(scope);
        Set<Integer> wardIds = locationService.findWardIdsWithin(filters.getCountyId(), filters.getSubCountyId(), filters.getWardId());

        Page<Participant> page = participantRepository.findAll(matchingFilters(filters, hiddenIds, wardIds, null), filters.toPageable());
        return ParticipantPageResponseDto.builder()
                .items(toResponseDtos(page.getContent(), scope))
                .page(page.getNumber() + 1)
                .pageSize(page.getSize())
                .totalItems(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .facets(facets.isEmpty() ? null : countFacets(facets, filters, hiddenIds, wardIds))
                .build();
    }

    /** One participant; 404 when missing, deleted, or enrolled only in pillars the caller can't read. */
    public ParticipantResponseDto getParticipant(final int participantId) {
        Participant participant = findLiveParticipant(participantId);
        access.requireVisible(access.findLiveEnrolments(participantId));
        return toResponseDto(participant);
    }

    /** A participant that isn't deleted, or 404. */
    Participant findLiveParticipant(final int participantId) {
        return participantRepository.findById(participantId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One participant as the portal shows them, with the pillars the caller may read; also what a write returns. */
    ParticipantResponseDto toResponseDto(final Participant participant) {
        return toResponseDtos(List.of(participant), access.findViewScope()).getFirst();
    }

    private List<ParticipantResponseDto> toResponseDtos(final List<Participant> participants, final PillarScope scope) {
        Map<Integer, WardPlaceDto> places = findPlaces(participants);
        Map<Integer, List<ParticipantEnrolmentDto>> enrolmentsByParticipant = enrolments.findLiveEnrolments(
                participants.stream().map(Participant::getId).toList());
        Map<Integer, String> pillarCodes = pillarService.findCodesById();
        return participants.stream()
                .map(participant -> {
                    List<String> codes = ParticipantAccess.visibleEnrolments(scope, enrolmentsByParticipant.getOrDefault(participant.getId(), List.of()))
                            .stream().map(enrolment -> pillarCodes.get(enrolment.getPillarId())).toList();
                    WardPlaceDto place = participant.getWardId() == null ? null : places.get(participant.getWardId());
                    return participantMapper.toResponseDto(participant, place, codes);
                })
                .toList();
    }

    private Map<Integer, WardPlaceDto> findPlaces(final List<Participant> participants) {
        return locationService.findWardPlaces(participants.stream().map(Participant::getWardId).filter(Objects::nonNull).distinct().toList());
    }

    /** The facets asked for, in the order sent; 422 for any but {@code status}, {@code personWithDisability} and {@code refugee}. */
    private static List<String> parseFacets(final String facet) {
        if (facet == null || facet.isBlank()) {
            return List.of();
        }
        List<String> facets = Arrays.stream(facet.split(",")).map(String::trim).filter(name -> !name.isEmpty()).distinct().toList();
        if (!FACETS.containsAll(facets)) {
            throw ValidationException.field("facet", "Use status, personWithDisability or refugee.");
        }
        return facets;
    }

    /** For each facet, the row count per value over the rows matching every filter except the facet's own. */
    private Map<String, Map<String, Long>> countFacets(final List<String> facets, final ParticipantFiltersDto filters,
                                                       final Set<Integer> hiddenIds, final Set<Integer> wardIds) {
        Map<String, Map<String, Long>> counts = new LinkedHashMap<>();
        for (String facet : facets) {
            Specification<Participant> rows = matchingFilters(filters, hiddenIds, wardIds, facet);
            Map<String, Long> countByValue = new LinkedHashMap<>();
            for (String value : facetValues(facet)) {
                countByValue.put(value, participantRepository.count(rows.and(havingFacetValue(facet, value))));
            }
            counts.put(facet, countByValue);
        }
        return counts;
    }

    /** The values a facet counts: every record status, or both flag values. */
    private static List<String> facetValues(final String facet) {
        return STATUS_FACET.equals(facet) ? Arrays.stream(RecordStatus.values()).map(Enum::name).toList() : FLAG_VALUES;
    }
}
