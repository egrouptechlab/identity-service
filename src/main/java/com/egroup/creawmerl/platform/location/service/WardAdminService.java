package com.egroup.creawmerl.platform.location.service;

import com.egroup.creawmerl.platform.location.dto.CreateWardDto;
import com.egroup.creawmerl.platform.location.dto.UpdateWardDto;
import com.egroup.creawmerl.platform.location.dto.WardResponseDto;
import com.egroup.creawmerl.platform.location.mapper.WardMapper;
import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.model.SubCounty;
import com.egroup.creawmerl.platform.location.model.Ward;
import com.egroup.creawmerl.platform.location.repository.CountyRepository;
import com.egroup.creawmerl.platform.location.repository.SubCountyRepository;
import com.egroup.creawmerl.platform.location.repository.WardRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.MapUtils;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isReactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.linkedIds;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireSameParent;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireUniqueName;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Managing wards under {@code /wards} (portal contract, Lookups). Each row carries its sub-county's and
 * county's names, retired or not. The sub-county is fixed after create; nothing is created or
 * reactivated under an inactive sub-county.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WardAdminService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateWardDto NO_CHANGES = new UpdateWardDto(null, null, null, null);


    private final CountyRepository countyRepository;
    private final SubCountyRepository subCountyRepository;
    private final WardRepository wardRepository;
    private final WardMapper wardMapper;

    /**
     * A page of wards, each with its sub-county's and county's names.
     * under the global {@code READ} gate.
     */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<WardResponseDto> listWards(final LookupFiltersDto filters) {
        Page<Ward> page = wardRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, SubCounty> subCounties = MapUtils.indexBy(subCountyRepository.findAllById(linkedIds(page, Ward::getSubCountyId)), SubCounty::getId);
        Map<Integer, County> counties = MapUtils.indexBy(countyRepository.findAllById(
                subCounties.values().stream().map(SubCounty::getCountyId).distinct().toList()), County::getId);
        return PaginatedResponseDto.from(page, ward -> {
            SubCounty subCounty = subCounties.get(ward.getSubCountyId());
            return wardMapper.toDto(ward, subCounty, subCounty == null ? null : counties.get(subCounty.getCountyId()));
        });
    }

    /** Creates under the global {@code WRITE} gate; 422 when the sub-county isn't active or the name is taken within it. */
    @Auditable
    @Transactional
    public WardResponseDto createWard(final CreateWardDto dto) {
        SubCounty subCounty = subCountyRepository.findById(dto.subCountyId()).filter(SubCounty::isActive)
                .orElseThrow(() -> ValidationException.field("sub_county_id", "Choose an active sub-county."));
        String name = dto.name().trim();
        requireUniqueName(wardRepository.findBySubCountyIdAndNameIgnoreCase(subCounty.getId(), name), null);

        Ward ward = new Ward();
        ward.setSubCountyId(subCounty.getId());
        ward.setName(name);
        wardRepository.saveAndFlush(ward);
        log.info("[WARD][Create] ward created: wardId={}", ward.getId());
        return wardMapper.toDto(ward, subCounty, countyRepository.findById(subCounty.getCountyId()).orElse(null));
    }

    /**
     * Updates under the global {@code UPDATE} gate; 404 when the ward doesn't exist. 422 on a different {@code sub_county_id}, a taken name,
     * or reactivation under an inactive sub-county.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public WardResponseDto updateWard(final int wardId, final UpdateWardDto dto) {
        return changeWard(wardId, dto, null);
    }

    /** Soft-deletes the ward, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public WardResponseDto deleteWard(final int wardId) {
        return changeWard(wardId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted ward (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public WardResponseDto restoreWard(final int wardId) {
        return changeWard(wardId, NO_CHANGES, false);
    }

    private WardResponseDto changeWard(final int wardId, final UpdateWardDto dto, final Boolean deleted) {
        Ward ward = wardRepository.findById(wardId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        SubCounty subCounty = subCountyRepository.findById(ward.getSubCountyId()).orElseThrow();
        boolean wasActive = ward.isActive();

        requireSameParent("sub_county_id", ward.getSubCountyId(), dto.subCountyId());
        if (dto.name() != null) {
            requireUniqueName(wardRepository.findBySubCountyIdAndNameIgnoreCase(subCounty.getId(), dto.name().trim()), wardId);
            ward.setName(dto.name().trim());
        }
        applyStatus(ward, dto.status(), dto.statusDescription(), deleted);

        if (isReactivated(wasActive, ward) && !subCounty.isActive()) {
            throw ValidationException.field("status", "The sub-county is not active.");
        }
        wardRepository.saveAndFlush(ward);
        log.info("[WARD][Change] ward {}: wardId={}, status={}", describeChange(deleted), wardId, ward.getStatus());
        return wardMapper.toDto(ward, subCounty, countyRepository.findById(subCounty.getCountyId()).orElse(null));
    }
}
