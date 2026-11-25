package com.egroup.creawmerl.platform.location.service;

import com.egroup.creawmerl.platform.location.dto.CountyResponseDto;
import com.egroup.creawmerl.platform.location.dto.CreateCountyDto;
import com.egroup.creawmerl.platform.location.dto.UpdateCountyDto;
import com.egroup.creawmerl.platform.location.mapper.CountyMapper;
import com.egroup.creawmerl.platform.location.model.County;
import com.egroup.creawmerl.platform.location.repository.CountyRepository;
import com.egroup.creawmerl.platform.location.repository.SubCountyRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isDeactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireUniqueName;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Managing counties under {@code /counties} (portal contract, Lookups). A county can't be retired
 * while it has active sub-counties.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CountyAdminService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateCountyDto NO_CHANGES = new UpdateCountyDto(null, null, null);


    private final CountyRepository countyRepository;
    private final SubCountyRepository subCountyRepository;
    private final CountyMapper countyMapper;

    /**
     * A page of counties.
     * under the global {@code READ} gate.
     */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<CountyResponseDto> listCounties(final LookupFiltersDto filters) {
        return PaginatedResponseDto.from(countyRepository.findWithFilters(filters, filters.toPageable()), countyMapper::toDto);
    }

    /** Creates under the global {@code WRITE} gate; 422 when the name is already taken. */
    @Auditable
    @Transactional
    public CountyResponseDto createCounty(final CreateCountyDto dto) {
        String name = dto.name().trim();
        requireUniqueName(countyRepository.findByNameIgnoreCase(name), null);

        County county = new County();
        county.setName(name);
        countyRepository.saveAndFlush(county);
        log.info("[COUNTY][Create] county created: countyId={}", county.getId());
        return countyMapper.toDto(county);
    }

    /**
     * Updates under the global {@code UPDATE} gate; 404 when the county doesn't exist. 422 on a taken name or when deactivating a county
     * that still has active sub-counties.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public CountyResponseDto updateCounty(final int countyId, final UpdateCountyDto dto) {
        return changeCounty(countyId, dto, null);
    }

    /** Soft-deletes the county, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public CountyResponseDto deleteCounty(final int countyId) {
        return changeCounty(countyId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted county (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public CountyResponseDto restoreCounty(final int countyId) {
        return changeCounty(countyId, NO_CHANGES, false);
    }

    private CountyResponseDto changeCounty(final int countyId, final UpdateCountyDto dto, final Boolean deleted) {
        County county = countyRepository.findById(countyId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        boolean wasActive = county.isActive();

        if (dto.name() != null) {
            requireUniqueName(countyRepository.findByNameIgnoreCase(dto.name().trim()), countyId);
            county.setName(dto.name().trim());
        }
        applyStatus(county, dto.status(), dto.statusDescription(), deleted);

        if (isDeactivated(wasActive, county) && subCountyRepository.existsByCountyIdAndStatusAndDeletedFalse(countyId, RecordStatus.ACTIVE.name())) {
            throw ValidationException.field("status", "Deactivate the county's sub-counties first.");
        }
        countyRepository.saveAndFlush(county);
        log.info("[COUNTY][Change] county {}: countyId={}, status={}", describeChange(deleted), countyId, county.getStatus());
        return countyMapper.toDto(county);
    }
}
