package com.egroup.creawmerl.platform.participants.service;

import com.egroup.creawmerl.platform.participants.model.Organisation;
import com.egroup.creawmerl.platform.participants.model.Participant;
import com.egroup.creawmerl.platform.participants.repository.OrganisationRepository;
import com.egroup.creawmerl.platform.participants.repository.ParticipantRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Read access to participants and organisations for the modules that point to them (enrolments and the
 * records under them): who exists, their names, and who matches a search. It checks no permission: the
 * calling module has already checked the pillar of its own row. Deleted rows are left out.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ParticipantDirectoryService {

    private final ParticipantRepository participantRepository;
    private final OrganisationRepository organisationRepository;

    public boolean isLiveParticipant(final int participantId) {
        return participantRepository.findById(participantId).filter(found -> !found.isDeleted()).isPresent();
    }

    public boolean isActiveParticipant(final int participantId) {
        return participantRepository.findById(participantId).filter(Participant::isActive).isPresent();
    }

    public boolean isLiveOrganisation(final int organisationId) {
        return organisationRepository.findById(organisationId).filter(found -> !found.isDeleted()).isPresent();
    }

    /** Full names by participant id. */
    public Map<Integer, String> findParticipantNames(final Collection<Integer> participantIds) {
        if (participantIds.isEmpty()) return Map.of();
        return participantRepository.findByIdInAndDeletedFalse(participantIds).stream()
                .collect(Collectors.toMap(Participant::getId, Participant::getFullName));
    }

    /** CREAW ids by participant id. */
    public Map<Integer, String> findParticipantCreawIds(final Collection<Integer> participantIds) {
        if (participantIds.isEmpty()) return Map.of();
        return participantRepository.findByIdInAndDeletedFalse(participantIds).stream()
                .collect(Collectors.toMap(Participant::getId, Participant::getCreawId));
    }

    /** Names by organisation id. */
    public Map<Integer, String> findOrganisationNames(final Collection<Integer> organisationIds) {
        if (organisationIds.isEmpty()) return Map.of();
        return organisationRepository.findByIdInAndDeletedFalse(organisationIds).stream()
                .collect(Collectors.toMap(Organisation::getId, Organisation::getName));
    }

    /** The distinct wards of these participants and organisations, deleted ones left out. */
    public Set<Integer> findWardIds(final Collection<Integer> participantIds, final Collection<Integer> organisationIds) {
        Set<Integer> wardIds = new HashSet<>();
        if (!participantIds.isEmpty()) wardIds.addAll(participantRepository.findWardIdsByIdIn(participantIds));
        if (!organisationIds.isEmpty()) wardIds.addAll(organisationRepository.findWardIdsByIdIn(organisationIds));
        return wardIds;
    }

    /** Ids of participants whose name or CREAW ID contains {@code search}, ignoring case. */
    public Set<Integer> findParticipantIdsMatching(final String search) {
        return participantRepository.findIdsMatching(toPattern(search));
    }

    /** Ids of organisations whose name contains {@code search}, ignoring case. */
    public Set<Integer> findOrganisationIdsMatching(final String search) {
        return organisationRepository.findIdsMatching(toPattern(search));
    }

    private static String toPattern(final String search) {
        return "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
    }
}
