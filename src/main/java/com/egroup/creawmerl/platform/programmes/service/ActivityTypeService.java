package com.egroup.creawmerl.platform.programmes.service;

import com.egroup.creawmerl.platform.pillar.service.PillarService;
import com.egroup.creawmerl.platform.programmes.dto.ActivityTypeResponseDto;
import com.egroup.creawmerl.platform.programmes.dto.CreateActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.dto.UpdateActivityTypeDto;
import com.egroup.creawmerl.platform.programmes.mapper.ActivityTypeMapper;
import com.egroup.creawmerl.platform.programmes.model.ActivityType;
import com.egroup.creawmerl.platform.programmes.repository.ActivityTypeRepository;
import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.shared.dto.LookupFiltersDto;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.dto.ReferenceListItemResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static com.egroup.creawmerl.shared.lookup.LookupRules.applyStatus;
import static com.egroup.creawmerl.shared.lookup.LookupRules.generateCode;
import static com.egroup.creawmerl.shared.lookup.LookupRules.isReactivated;
import static com.egroup.creawmerl.shared.lookup.LookupRules.numbered;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireSameParent;
import static com.egroup.creawmerl.shared.lookup.LookupRules.requireUniqueName;
import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;
import static com.egroup.creawmerl.shared.lookup.LookupRules.describeChange;

/**
 * The kinds of programme activity each pillar runs, under {@code /activity-types} (portal contract,
 * Lookups). Name and code are unique within the pillar; the code is generated from the name on
 * create and never changes. The pillar is fixed after create, and must be active to create or
 * reactivate under it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ActivityTypeService {

    /** A change of no fields, for deleting and restoring. */
    private static final UpdateActivityTypeDto NO_CHANGES = new UpdateActivityTypeDto(null, null, null, null, null);


    private final ActivityTypeRepository activityTypeRepository;
    private final PillarService pillarService;
    private final ActivityTypeMapper activityTypeMapper;

    /**
     * A page of activity types, each with its pillar's name, under the global {@code READ} gate.
     */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<ActivityTypeResponseDto> listActivityTypes(final LookupFiltersDto filters) {
        Map<Integer, String> pillarNames = pillarService.findNamesById();
        return PaginatedResponseDto.from(activityTypeRepository.findWithFilters(filters, filters.toPageable()),
                activityType -> activityTypeMapper.toDto(activityType, pillarNames.get(activityType.getPillarId())));
    }

    /** The {@code ACTIVITY_TYPE} options in {@code /references}: every activity type that isn't deleted, by name, under its pillar's code. */
    @Transactional(readOnly = true)
    public List<ReferenceListItemResponseDto> listOptions() {
        Map<Integer, String> pillarCodes = pillarService.findCodesById();
        return numbered(activityTypeRepository.findByDeletedFalseOrderByName(),
                (activityType, order) -> activityTypeMapper.toListItemDto(activityType, order, pillarCodes.get(activityType.getPillarId())));
    }

    /** Creates under the global {@code WRITE} gate; 422 when the pillar isn't active or the name is taken within it. */
    @Auditable
    @Transactional
    public ActivityTypeResponseDto createActivityType(final CreateActivityTypeDto dto) {
        Integer pillarId = requireActivePillar(dto.pillarId());
        String name = dto.name().trim();
        requireUniqueName(activityTypeRepository.findByPillarIdAndNameIgnoreCase(pillarId, name), null);

        ActivityType activityType = new ActivityType();
        activityType.setPillarId(pillarId);
        activityType.setName(name);
        activityType.setDescription(trimToNull(dto.description()));
        activityType.setCode(generateCode(name, code -> activityTypeRepository.existsByPillarIdAndCode(pillarId, code)));
        activityTypeRepository.saveAndFlush(activityType);
        log.info("[ACTIVITY_TYPE][Create] activity type created: activityTypeId={}", activityType.getId());
        return toDto(activityType);
    }

    /**
     * Updates under the global {@code UPDATE} gate; 404 when the activity type doesn't exist. 422 on a different {@code pillar_id}, a taken name,
     * or reactivation under an inactive pillar.
     */
    @Auditable(payloadIndex = 1)
    @Transactional
    public ActivityTypeResponseDto updateActivityType(final int activityTypeId, final UpdateActivityTypeDto dto) {
        return changeActivityType(activityTypeId, dto, null);
    }

    /** Soft-deletes the activity type, with the same checks as switching it off (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public ActivityTypeResponseDto deleteActivityType(final int activityTypeId) {
        return changeActivityType(activityTypeId, NO_CHANGES, true);
    }

    /** Restores a soft-deleted activity type (MASTER_DATA_DELETE at the route). */
    @Auditable(payloadIndex = -1)
    @Transactional
    public ActivityTypeResponseDto restoreActivityType(final int activityTypeId) {
        return changeActivityType(activityTypeId, NO_CHANGES, false);
    }

    private ActivityTypeResponseDto changeActivityType(final int activityTypeId, final UpdateActivityTypeDto dto, final Boolean deleted) {
        ActivityType activityType = activityTypeRepository.findById(activityTypeId).orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
        boolean wasActive = activityType.isActive();

        requireSameParent("pillar_id", activityType.getPillarId(), dto.pillarId());
        if (dto.name() != null) {
            requireUniqueName(activityTypeRepository.findByPillarIdAndNameIgnoreCase(activityType.getPillarId(), dto.name().trim()), activityTypeId);
            activityType.setName(dto.name().trim());
        }
        if (dto.description() != null) activityType.setDescription(trimToNull(dto.description()));
        applyStatus(activityType, dto.status(), dto.statusDescription(), deleted);

        if (isReactivated(wasActive, activityType) && !pillarService.isActive(activityType.getPillarId())) {
            throw ValidationException.field("status", "The pillar is not active.");
        }
        activityTypeRepository.saveAndFlush(activityType);
        log.info("[ACTIVITY_TYPE][Change] activity type {}: activityTypeId={}, status={}", describeChange(deleted), activityTypeId, activityType.getStatus());
        return toDto(activityType);
    }

    /** {@code pillarId} when it names an active pillar (or is {@code null}); otherwise 422. */
    private Integer requireActivePillar(final Integer pillarId) {
        if (pillarId != null && !pillarService.isActive(pillarId)) {
            throw ValidationException.field("pillar_id", "Choose an active pillar.");
        }
        return pillarId;
    }

    private ActivityTypeResponseDto toDto(final ActivityType activityType) {
        return activityTypeMapper.toDto(activityType, pillarService.findNamesById().get(activityType.getPillarId()));
    }
}
