package com.egroup.creawmerl.platform.location.service;

import com.egroup.creawmerl.platform.location.dto.CreateSubCountyDto;
import com.egroup.creawmerl.platform.location.dto.SubCountyResponseDto;
import com.egroup.creawmerl.platform.location.dto.UpdateSubCountyDto;
import com.egroup.creawmerl.platform.location.mapper.SubCountyMapper;
import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.platform.location.repository.CountyRepository;
import com.egroup.creawmerl.platform.location.repository.SubCountyRepository;
import com.egroup.creawmerl.platform.location.repository.WardRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isDeactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isReactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.linkedIds;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireSameParent;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireUniqueName;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Managing sub-counties under {@code /sub-counties} (portal contract, Lookups). Each row carries its
 * county's name, retired or not. The county is fixed after create; nothing is created or reactivated
 * under an inactive county; a sub-county can't be retired while it has active wards.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubCountyAdminService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateSubCountyDto NO_CHANGES = new UpdateSubCountyDto(null, null, null, null);


    private final CountyRepository countyRepository;
    private final SubCountyRepository subCountyRepository;
    private final WardRepository wardRepository;
    private final SubCountyMapper subCountyMapper;

    /**
     * A page of sub-counties, each with its county's name.
     * under the global {@code READ} gate.
     */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<SubCountyResponseDto> listSubCounties(final LookupFiltersDto filters) {
        Page<SubCounty> page = subCountyRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, County> counties = MapUtils.indexBy(countyRepository.findAllById(linkedIds(page, SubCounty::getCountyId)), County::getId);
        return PaginatedResponseDto.from(page, subCounty -> {
            County county = counties.get(subCounty.getCountyId());
            return subCountyMapper.toDto(subCounty, county == null ? null : county.getName());
        });
    }

    /** Creates under the global {@code WRITE} gate; 422 when the county isn't active or the name is taken within it. */
    @Auditable
    @Transactional
    public SubCountyResponseDto createSubCounty(final CreateSubCountyDto dto) {
        County county = countyRepository.findById(dto.countyId()).filter(County::isActive)
                .orElseThrow(() -> ValidationException.field("county_id", "Choose an active county."));
        String name = dto.name().trim();
        requireUniqueName(subCountyRepository.findByCountyIdAndNameIgnoreCase(county.getId(), name), null);

        SubCounty subCounty = new SubCounty();
        subCounty.setCountyId(county.getId());
        subCounty.setName(name);
        subCountyRepository.saveAndFlush(subCounty);
        log.info("[SUB_COUNTY][Create] sub-county created: subCountyId={}", subCounty.getId());
        return subCountyMapper.toDto(subCounty, county.getName());
    }

    /**
     * Updates under the global {@code UPDATE} gate; 404 when the sub-county doesn't exist. 422 on a different {@code county_id}, a taken name,
     * reactivation under an inactive county, or deactivation while it has active wards.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public SubCountyResponseDto updateSubCounty(final int subCountyId, final UpdateSubCountyDto dto) {
        return changeSubCounty(subCountyId, dto, null);
    }

    /** Soft-deletes the sub-county, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public SubCountyResponseDto deleteSubCounty(final int subCountyId) {
        return changeSubCounty(subCountyId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted sub-county (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public SubCountyResponseDto restoreSubCounty(final int subCountyId) {
        return changeSubCounty(subCountyId, NO_CHANGES, false);
    }

    private SubCountyResponseDto changeSubCounty(final int subCountyId, final UpdateSubCountyDto dto, final Boolean deleted) {
        SubCounty subCounty = subCountyRepository.findById(subCountyId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        County county = countyRepository.findById(subCounty.getCountyId()).orElseThrow();
        boolean wasActive = subCounty.isActive();

        requireSameParent("county_id", subCounty.getCountyId(), dto.countyId());
        if (dto.name() != null) {
            requireUniqueName(subCountyRepository.findByCountyIdAndNameIgnoreCase(county.getId(), dto.name().trim()), subCountyId);
            subCounty.setName(dto.name().trim());
        }
        applyStatus(subCounty, dto.status(), dto.statusDescription(), deleted);

        if (isReactivated(wasActive, subCounty) && !county.isActive()) {
            throw ValidationException.field("status", "The county is not active.");
        }
        if (isDeactivated(wasActive, subCounty) && wardRepository.existsBySubCountyIdAndStatusAndDeletedFalse(subCountyId, RecordStatus.ACTIVE.name())) {
            throw ValidationException.field("status", "Deactivate the sub-county's wards first.");
        }
        subCountyRepository.saveAndFlush(subCounty);
        log.info("[SUB_COUNTY][Change] sub-county {}: subCountyId={}, status={}", describeChange(deleted), subCountyId, subCounty.getStatus());
        return subCountyMapper.toDto(subCounty, county.getName());
    }
}
