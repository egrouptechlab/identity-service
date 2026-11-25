package com.egroup.creawmerl.platform.pillar.service;

import com.egroup.creawmerl.platform.pillar.dto.CreatePillarDto;
import com.egroup.creawmerl.platform.pillar.dto.PillarResponseDto;
import com.egroup.creawmerl.platform.pillar.dto.UpdatePillarDto;
import com.egroup.creawmerl.platform.pillar.mapper.PillarMapper;
import com.egroup.creawmerl.platform.pillar.model.Pillar;
import com.egroup.creawmerl.platform.pillar.repository.PillarRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.dto.UserAccount;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserAccountService;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isReactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.linkedIds;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * Pillar management under {@code /pillars} (portal contract, Lookups). The code is unique
 * ignoring case and fixed after create. The lead must be an active user. Pillar status is workflow
 * metadata and does not change the global permissions attached to user-role assignments.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PillarAdminService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdatePillarDto NO_CHANGES = UpdatePillarDto.builder().build();

    private final PillarRepository pillarRepository;
    private final UserAccountService userAccountService;
    private final UserDirectoryService userDirectoryService;
    private final PillarMapper pillarMapper;

    /** A page of pillars with their lead's name under the global {@code READ} gate. */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<PillarResponseDto> listPillars(final LookupFiltersDto filters) {
        Page<Pillar> page = pillarRepository.findWithFilters(filters, filters.toPageable());
        Map<Integer, String> leadNames = userDirectoryService.findFullNames(linkedIds(page, Pillar::getLeadUserId));
        return PaginatedResponseDto.from(page, pillar -> pillarMapper.toDto(pillar, leadNames.get(pillar.getLeadUserId())));
    }

    /** Creates a pillar under the global {@code WRITE} gate; 422 for a duplicate code or an inactive lead. */
    @Auditable
    @Transactional
    public PillarResponseDto createPillar(final CreatePillarDto dto) {
        requireNotRetiredPillarCode(dto.code());
        if (pillarRepository.findByCodeIgnoreCase(dto.code()).isPresent()) {
            throw ValidationException.duplicate("code", "A pillar with this code already exists.");
        }
        Pillar pillar = new Pillar();
        pillar.setCode(dto.code());
        pillar.setName(dto.name().trim());
        pillar.setFocusDescription(trimToNull(dto.focusDescription()));
        pillar.setLeadUserId(requireActiveLead(dto.leadUserId()));
        pillarRepository.saveAndFlush(pillar);
        log.info("[PILLAR][Create] pillar created: pillarId={}, code={}", pillar.getId(), pillar.getCode());
        return toDto(pillar);
    }

    /**
     * Applies the fields sent; 404 when the pillar doesn't exist and 422 when {@code code} differs.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public PillarResponseDto updatePillar(final int pillarId, final UpdatePillarDto dto) {
        return changePillar(pillarId, dto, null);
    }

    /** Soft-deletes the pillar, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public PillarResponseDto deletePillar(final int pillarId) {
        return changePillar(pillarId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted pillar (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public PillarResponseDto restorePillar(final int pillarId) {
        return changePillar(pillarId, NO_CHANGES, false);
    }

    private PillarResponseDto changePillar(final int pillarId, final UpdatePillarDto dto, final Boolean deleted) {
        Pillar pillar = pillarRepository.findById(pillarId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        if ("SKILLING".equalsIgnoreCase(pillar.getCode())) {
            throw ValidationException.field("code", "Skills training is part of WEE, not a standalone pillar.");
        }
        boolean wasActive = pillar.isActive();

        if (dto.getCode() != null && !dto.getCode().equals(pillar.getCode())) {
            throw ValidationException.field("code", "A pillar's code can't change after it is created.");
        }
        if (dto.getName() != null) pillar.setName(dto.getName().trim());
        if (dto.getFocusDescription() != null) pillar.setFocusDescription(trimToNull(dto.getFocusDescription()));
        if (dto.getLeadUserId() != null) pillar.setLeadUserId(requireActiveLead(dto.getLeadUserId()));
        applyStatus(pillar, dto.getStatus(), dto.getStatusDescription(), deleted);

        pillarRepository.saveAndFlush(pillar);
        log.info("[PILLAR][Change] pillar {}: pillarId={}, code={}, status={}", describeChange(deleted), pillarId, pillar.getCode(), pillar.getStatus());
        return toDto(pillar);
    }

    /** {@code leadUserId} when it names an active user (or is {@code null}); otherwise 422. */
    private Integer requireActiveLead(final Integer leadUserId) {
        if (leadUserId != null && userAccountService.findById(leadUserId).filter(UserAccount::canSignIn).isEmpty()) {
            throw ValidationException.field("lead_user_id", "Choose an active user.");
        }
        return leadUserId;
    }

    private static void requireNotRetiredPillarCode(final String code) {
        if ("SKILLING".equalsIgnoreCase(code)) {
            throw ValidationException.field("code", "Skills training is part of WEE, not a standalone pillar.");
        }
    }

    private PillarResponseDto toDto(final Pillar pillar) {
        String leadUserName = pillar.getLeadUserId() == null ? null
                : userDirectoryService.findFullNames(List.of(pillar.getLeadUserId())).get(pillar.getLeadUserId());
        return pillarMapper.toDto(pillar, leadUserName);
    }
}
