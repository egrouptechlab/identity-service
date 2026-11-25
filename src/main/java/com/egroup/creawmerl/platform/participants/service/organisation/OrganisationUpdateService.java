package com.egroup.creawmerl.platform.participants.service.organisation;

import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.participants.dto.CreateOrganisationDto;
import com.egroup.creawmerl.platform.participants.dto.OrganisationResponseDto;
import com.egroup.creawmerl.platform.participants.dto.UpdateOrganisationDto;
import com.egroup.creawmerl.platform.participants.mapper.OrganisationMapper;
import com.egroup.creawmerl.platform.participants.model.Organisation;
import com.egroup.creawmerl.platform.participants.repository.OrganisationRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;

/**
 * Registers and edits organisations: {@code PARTICIPANT_WRITE} or {@code PARTICIPANT_UPDATE} for the
 * WROs pillar (403 otherwise). Enrolling an organisation is a second call, to {@code enrolment}; due
 * diligence is set only by {@code wros}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrganisationUpdateService {

    private final OrganisationRepository organisationRepository;
    private final OrganisationQueryService queryService;
    private final OrganisationMapper organisationMapper;
    private final LocationService locationService;

    /** Creates an organisation; 403 as above, 422 for an inactive ward. */
    @Auditable
    @Transactional
    public OrganisationResponseDto createOrganisation(final CreateOrganisationDto dto) {
        queryService.requireForWros(PermissionCode.PARTICIPANT_WRITE);
        requireActiveWard(dto.getWardId());
        Organisation organisation = organisationMapper.toNewOrganisation(dto);
        organisationRepository.saveAndFlush(organisation);
        log.info("[ORGANISATION][Create] organisation created: organisationId={}, wardId={}", organisation.getId(), organisation.getWardId());
        return queryService.toResponseDto(organisation);
    }

    /** Applies the fields sent; 403 as above, 404 when missing or deleted, 422 for an inactive ward. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public OrganisationResponseDto updateOrganisation(final int organisationId, final UpdateOrganisationDto dto) {
        queryService.requireForWros(PermissionCode.PARTICIPANT_UPDATE);
        Organisation organisation = queryService.findLiveOrganisation(organisationId);
        if (dto.getWardId() != null && !dto.getWardId().equals(organisation.getWardId())) {
            requireActiveWard(dto.getWardId());
            organisation.setWardId(dto.getWardId());
        }
        organisationMapper.applyChanges(organisation, dto);
        applyStatus(organisation, dto.getStatus(), dto.getStatusDescription(), null);
        organisationRepository.saveAndFlush(organisation);
        log.info("[ORGANISATION][Update] organisation updated: organisationId={}, status={}", organisationId, organisation.getStatus());
        return queryService.toResponseDto(organisation);
    }

    private void requireActiveWard(final Integer wardId) {
        if (wardId != null && !locationService.isWardActive(wardId)) {
            throw ValidationException.field("wardId", "Choose an active ward.");
        }
    }
}
