package com.egroup.creawmerl.platform.people.service;

import com.egroup.creawmerl.platform.location.service.LocationService;
import com.egroup.creawmerl.platform.people.dto.CreatePartnerInstitutionDto;
import com.egroup.creawmerl.platform.people.dto.FacilityOptionDto;
import com.egroup.creawmerl.platform.people.dto.PartnerInstitutionResponseDto;
import com.egroup.creawmerl.platform.people.dto.UpdatePartnerInstitutionDto;
import com.egroup.creawmerl.platform.people.mapper.PartnerInstitutionMapper;
import com.egroup.creawmerl.platform.people.model.PartnerInstitution;
import com.egroup.creawmerl.platform.people.repository.PartnerInstitutionRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.linkedIds;
import static com.egroup.creawmerl.shared.lookup.LookupRules.numbered;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * The institutions CREAW refers people to and trains with, under {@code /partner-institutions}
 * (portal contract, Lookups). They have no unique key. The county is a plain link: it may change,
 * but only to an active county.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PartnerInstitutionService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdatePartnerInstitutionDto NO_CHANGES = UpdatePartnerInstitutionDto.builder().build();


    private final PartnerInstitutionRepository partnerInstitutionRepository;
    private final LocationService locationService;
    private final PartnerInstitutionMapper partnerInstitutionMapper;

    /** A page of institutions under the global {@code READ} gate. */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<PartnerInstitutionResponseDto> listPartnerInstitutions(final LookupFiltersDto filters) {
        Page<PartnerInstitution> page = partnerInstitutionRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, String> countyNames = locationService.findCountyNames(linkedIds(page, PartnerInstitution::getCountyId));
        return PaginatedResponseDto.from(page, institution ->
                partnerInstitutionMapper.toDto(institution, countyNames.get(institution.getCountyId())));
    }

    /** The {@code PARTNER_INSTITUTION} options in {@code /references}: every institution that isn't deleted, by name. */
    @Transactional(readOnly = true)
    public List<ReferenceListItemResponseDto> listOptions() {
        return numbered(partnerInstitutionRepository.findByDeletedFalseOrderByName(), partnerInstitutionMapper::toListItemDto);
    }

    /** The facilities participants can rate over the channels: active institutions whose type isn't excluded, by name. */
    @Transactional(readOnly = true)
    public List<FacilityOptionDto> listActiveFacilities(final Collection<String> excludedTypes) {
        return partnerInstitutionRepository.findByDeletedFalseOrderByName().stream()
                .filter(PartnerInstitution::isActive)
                .filter(institution -> !excludedTypes.contains(institution.getInstitutionType()))
                .map(partnerInstitutionMapper::toFacilityDto)
                .toList();
    }

    /** Whether the institution is active, so a new referral may go to it. */
    @Transactional(readOnly = true)
    public boolean isActive(final int institutionId) {
        return partnerInstitutionRepository.findById(institutionId).filter(PartnerInstitution::isActive).isPresent();
    }

    /** The id of an active institution with this name, ignoring case. */
    @Transactional(readOnly = true)
    public Optional<Integer> findActiveIdByName(final String name) {
        List<PartnerInstitution> matches = partnerInstitutionRepository
                .findByNameIgnoreCaseAndDeletedFalseAndStatus(name.trim(), "ACTIVE").stream()
                .filter(PartnerInstitution::isActive)
                .toList();
        return matches.size() == 1 ? Optional.of(matches.getFirst().getId()) : Optional.empty();
    }

    /** Names by institution id, retired and deleted ones included, so old records still show them. */
    @Transactional(readOnly = true)
    public Map<Integer, String> findNames(final Collection<Integer> institutionIds) {
        return partnerInstitutionRepository.findAllById(institutionIds).stream()
                .collect(Collectors.toMap(PartnerInstitution::getId, PartnerInstitution::getName));
    }

    /** Creates an institution under the global {@code WRITE} gate; 422 for an inactive county. */
    @Auditable
    @Transactional
    public PartnerInstitutionResponseDto createPartnerInstitution(final CreatePartnerInstitutionDto dto) {
        PartnerInstitution institution = new PartnerInstitution();
        institution.setName(dto.name().trim());
        institution.setInstitutionType(dto.institutionType());
        institution.setCountyId(requireActiveCounty(dto.countyId()));
        institution.setContactDetails(trimToNull(dto.contactDetails()));
        partnerInstitutionRepository.saveAndFlush(institution);
        log.info("[PARTNER_INSTITUTION][Create] partner institution created: institutionId={}", institution.getId());
        return toDto(institution);
    }

    /** Applies the fields sent under the global {@code UPDATE} gate; 404 when the institution doesn't exist. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public PartnerInstitutionResponseDto updatePartnerInstitution(final int institutionId, final UpdatePartnerInstitutionDto dto) {
        return changePartnerInstitution(institutionId, dto, null);
    }

    /** Soft-deletes the partner institution, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public PartnerInstitutionResponseDto deletePartnerInstitution(final int institutionId) {
        return changePartnerInstitution(institutionId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted partner institution (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public PartnerInstitutionResponseDto restorePartnerInstitution(final int institutionId) {
        return changePartnerInstitution(institutionId, NO_CHANGES, false);
    }

    private PartnerInstitutionResponseDto changePartnerInstitution(final int institutionId, final UpdatePartnerInstitutionDto dto, final Boolean deleted) {
        PartnerInstitution institution = partnerInstitutionRepository.findById(institutionId)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));

        if (dto.getName() != null) institution.setName(dto.getName().trim());
        if (dto.getInstitutionType() != null) institution.setInstitutionType(dto.getInstitutionType());
        if (dto.getCountyId() != null && !dto.getCountyId().equals(institution.getCountyId())) institution.setCountyId(requireActiveCounty(dto.getCountyId()));
        if (dto.getContactDetails() != null) institution.setContactDetails(trimToNull(dto.getContactDetails()));
        applyStatus(institution, dto.getStatus(), dto.getStatusDescription(), deleted);
        partnerInstitutionRepository.saveAndFlush(institution);
        log.info("[PARTNER_INSTITUTION][Change] partner institution {}: institutionId={}, status={}", describeChange(deleted), institutionId, institution.getStatus());
        return toDto(institution);
    }

    /** {@code countyId} when it names an active county (or is {@code null}); otherwise 422. */
    private Integer requireActiveCounty(final Integer countyId) {
        if (countyId != null && !locationService.isCountyActive(countyId)) {
            throw ValidationException.field("county_id", "Choose an active county.");
        }
        return countyId;
    }

    private PartnerInstitutionResponseDto toDto(final PartnerInstitution institution) {
        Integer countyId = institution.getCountyId();
        return partnerInstitutionMapper.toDto(institution, countyId == null ? null : locationService.findCountyNames(List.of(countyId)).get(countyId));
    }
}
