package com.egroup.creawmerl.platform.projects.service;

import com.egroup.creawmerl.platform.projects.dto.CreateDonorDto;
import com.egroup.creawmerl.platform.projects.dto.DonorResponseDto;
import com.egroup.creawmerl.platform.projects.dto.UpdateDonorDto;
import com.egroup.creawmerl.platform.projects.mapper.DonorMapper;
import com.egroup.creawmerl.platform.projects.model.Donor;
import com.egroup.creawmerl.platform.projects.repository.DonorRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.projects.repository.ProjectRepository;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.numbered;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireUniqueName;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/** Donors under {@code /donors} (portal contract, Donors and Lookups). Names are unique ignoring case. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DonorService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateDonorDto NO_CHANGES = new UpdateDonorDto(null, null, null, null);

    private final DonorRepository donorRepository;
    private final DonorMapper donorMapper;
    private final ProjectRepository projectRepository;

    /** A page of donors; global {@code READ} applies, including when deleted rows are requested. */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<DonorResponseDto> listDonors(final LookupFiltersDto filters) {
        return PaginatedResponseDto.from(donorRepository.findWithFilters(filters, filters.toPageable()), donorMapper::toDto);
    }

    /** The {@code DONOR} options in {@code /references}: every donor that isn't deleted, by name. */
    @Transactional(readOnly = true)
    public List<ReferenceListItemResponseDto> listOptions() {
        return numbered(donorRepository.findByDeletedFalseOrderByName(), donorMapper::toListItemDto);
    }

    /** Creates a donor under the global {@code WRITE} gate; 422 for a duplicate name. */
    @Auditable
    @Transactional
    public DonorResponseDto createDonor(final CreateDonorDto dto) {
        String name = dto.name().trim();
        requireUniqueName(donorRepository.findByNameIgnoreCase(name), null);

        Donor donor = new Donor();
        donor.setName(name);
        donor.setNotes(trimToNull(dto.notes()));
        donorRepository.saveAndFlush(donor);
        log.info("[DONOR][Create] donor created: donorId={}", donor.getId());
        return donorMapper.toDto(donor);
    }

    /** Applies the fields sent; 404 when the donor doesn't exist, 422 for a duplicate name. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public DonorResponseDto updateDonor(final int donorId, final UpdateDonorDto dto) {
        return changeDonor(donorId, dto, null);
    }

    /** Soft-deletes the donor, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public DonorResponseDto deleteDonor(final int donorId) {
        return changeDonor(donorId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted donor (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public DonorResponseDto restoreDonor(final int donorId) {
        return changeDonor(donorId, NO_CHANGES, false);
    }

    private DonorResponseDto changeDonor(final int donorId, final UpdateDonorDto dto, final Boolean deleted) {
        if (Boolean.TRUE.equals(deleted) && projectRepository.existsByDonorIdAndDeletedFalse(donorId)) {
            throw ValidationException.field("id", "Donors with projects can't be deleted.");
        }
        Donor donor = donorRepository.findById(donorId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));

        if (dto.name() != null) {
            requireUniqueName(donorRepository.findByNameIgnoreCase(dto.name().trim()), donorId);
            donor.setName(dto.name().trim());
        }
        if (dto.notes() != null) donor.setNotes(trimToNull(dto.notes()));
        applyStatus(donor, dto.status(), dto.statusDescription(), deleted);
        donorRepository.saveAndFlush(donor);
        log.info("[DONOR][Change] donor {}: donorId={}, status={}", describeChange(deleted), donorId, donor.getStatus());
        return donorMapper.toDto(donor);
    }

    @Transactional(readOnly = true)
    public DonorResponseDto getDonor(final Integer id) {
        return donorRepository.findById(id).filter(donor -> !donor.isDeleted()).map(donorMapper::toDto)
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Map<Integer, String> findNamesById(final Collection<Integer> ids) {
        return donorRepository.findAllById(ids).stream().collect(Collectors.toMap(Donor::getId, Donor::getName));
    }
}
