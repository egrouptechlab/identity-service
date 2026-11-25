package com.egroup.creawmerl.platform.participants.service.organisation;

import com.egroup.creawmerl.platform.location.dto.WardPlaceDto;
import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.OrganisationAssessmentDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationFiltersDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationResponseDto;
import com.egroup.creawmerl.platform.participants.mapper.OrganisationMapper;
import com.egroup.creawmerl.platform.participants.model.Organisation;
import com.egroup.creawmerl.platform.participants.repository.OrganisationRepository;
import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Reads the organisation register, which belongs to the WROs pillar: {@code PARTICIPANT_READ} there (403 otherwise). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrganisationQueryService {

    /** Stands in for "no ward matches" in an {@code in} list, which can't be empty; ids are positive. */
    private static final Set<Integer> NO_WARDS = Set.of(0);

    private final OrganisationRepository organisationRepository;
    private final LocationService locationService;
    private final PillarService pillarService;
    private final PermissionEvaluator permissionEvaluator;
    private final OrganisationMapper organisationMapper;

    /** A page of organisations that aren't deleted, filtered. */
    public PaginatedResponseDto<OrganisationResponseDto> listOrganisations(final OrganisationFiltersDto filters) {
        requireForWros(PermissionCode.PARTICIPANT_READ);
        Set<Integer> wardIds = locationService.findWardIdsWithin(filters.getCountyId(), filters.getSubCountyId(), filters.getWardId());
        boolean anyWard = wardIds == null;
        Page<Organisation> page = organisationRepository.findWithFilters(filters, anyWard,
                anyWard || wardIds.isEmpty() ? NO_WARDS : wardIds, filters.toPageable());
        Map<Integer, WardPlaceDto> places = findPlaces(page.getContent());
        return PaginatedResponseDto.from(page, organisation -> organisationMapper.toResponseDto(organisation, placeOf(organisation, places)));
    }

    /** One organisation; 404 when missing or deleted. */
    public OrganisationResponseDto getOrganisation(final int organisationId) {
        requireForWros(PermissionCode.PARTICIPANT_READ);
        return toResponseDto(findLiveOrganisation(organisationId));
    }

    /** Live WRO organisations for assessment form options; the calling WRO service checks record access first. */
    public List<OrganisationAssessmentDto> listForAssessments() {
        return organisationRepository.findByDeletedFalseAndStatusOrderById("ACTIVE").stream()
                .map(this::toAssessmentDto).toList();
    }

    /** Not-deleted WRO organisations by id for assessment reads; the WRO service checks record access first. */
    public Map<Integer, OrganisationAssessmentDto> findForAssessments(final Collection<Integer> organisationIds) {
        return organisationRepository.findByIdInAndDeletedFalse(organisationIds).stream()
                .collect(Collectors.toMap(Organisation::getId, this::toAssessmentDto));
    }

    /** Organisation ids matching the assessment search, for the WRO service's owning-table query. */
    public Set<Integer> findAssessmentOrganisationIdsMatching(final String searchPattern) {
        return organisationRepository.findIdsMatching(searchPattern);
    }

    /** Changes due-diligence status within the calling assessment transaction. */
    @Transactional
    public void updateDueDiligenceStatus(final int organisationId, final String status) {
        if (status == null || !Set.of(Organisation.DUE_DILIGENCE_NOT_STARTED, Organisation.DUE_DILIGENCE_IN_PROGRESS,
                Organisation.DUE_DILIGENCE_PASSED).contains(status)) {
            throw ValidationException.field("dueDiligenceStatus", "Choose a valid due-diligence status.");
        }
        Organisation organisation = findLiveOrganisation(organisationId);
        organisation.setDueDiligenceStatus(status);
        organisationRepository.saveAndFlush(organisation);
    }

    /** An organisation that isn't deleted, or 404. */
    Organisation findLiveOrganisation(final int organisationId) {
        return organisationRepository.findById(organisationId).filter(found -> !found.isDeleted())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** 403 unless the caller holds {@code code} for the WROs pillar, where organisations belong. */
    void requireForWros(final PermissionCode code) {
        if (!permissionEvaluator.holds(code, findWrosPillarId())) {
            throw new ForbiddenException(UserMessages.NO_PERMISSION);
        }
    }

    /** The WROs pillar's id, where organisation permissions are checked. */
    int findWrosPillarId() {
        return pillarService.findActivePillarId(Organisation.PILLAR_CODE).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** One organisation with its place; also what a write returns. */
    OrganisationResponseDto toResponseDto(final Organisation organisation) {
        return organisationMapper.toResponseDto(organisation, placeOf(organisation, findPlaces(List.of(organisation))));
    }

    private OrganisationAssessmentDto toAssessmentDto(final Organisation organisation) {
        return new OrganisationAssessmentDto(organisation.getId(), organisation.getName(), organisation.getDueDiligenceStatus());
    }

    private Map<Integer, WardPlaceDto> findPlaces(final List<Organisation> organisations) {
        return locationService.findWardPlaces(organisations.stream().map(Organisation::getWardId).filter(Objects::nonNull).distinct().toList());
    }

    private static WardPlaceDto placeOf(final Organisation organisation, final Map<Integer, WardPlaceDto> places) {
        return organisation.getWardId() == null ? null : places.get(organisation.getWardId());
    }
}
