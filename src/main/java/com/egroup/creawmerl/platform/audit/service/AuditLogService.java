package com.egroup.creawmerl.platform.audit.service;

import com.egroup.creawmerl.platform.audit.dto.AuditLogFiltersDto;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.mapper.AuditLogMapper;
import com.egroup.creawmerl.platform.audit.model.AuditLog;
import com.egroup.creawmerl.platform.audit.repository.AuditLogRepository;
import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Reads the audit log. Rows are paged in SQL, newest first by default, and returned exactly as stored.
 *
 * <p>Dates in {@code from}/{@code to} are days in {@code Africa/Nairobi}, both inclusive.</p>
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    /** A search that could be an entity id: up to 9 digits, so it fits an int. */
    private static final String WHOLE_NUMBER = "\\d{1,9}";

    private final AuditLogRepository auditLogRepository;
    private final UserDirectoryService userDirectoryService;
    private final AuditLogMapper auditLogMapper;

    /** One page of entries (newest first by default); 422 when {@code from} is after {@code to}. */
    @Transactional(readOnly = true)
    public PaginatedResponseDto<AuditLogResponseDto> listLogs(final AuditLogFiltersDto filters) {
        if (filters.getFrom() != null && filters.getTo() != null && filters.getFrom().isAfter(filters.getTo())) {
            throw ValidationException.field("from", "The start date is after the end date.");
        }
        Sort sort = Sort.by(filters.ascending() ? Sort.Direction.ASC : Sort.Direction.DESC, filters.sortProperty())
                .and(Sort.by(Sort.Direction.DESC, "id"));
        Page<AuditLog> page = auditLogRepository.findAll(buildSpecification(filters), PageRequest.of(filters.getPage() - 1, filters.getPageSize(), sort));

        return new PaginatedResponseDto<>(toResponseDtos(page.getContent()), filters.getPage(), filters.getPageSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    /** One entry, or 404 when it doesn't exist. */
    @Transactional(readOnly = true)
    public AuditLogResponseDto getLog(final int id) {
        return auditLogRepository.findById(id)
                .map(auditLog -> toResponseDtos(List.of(auditLog)).getFirst())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** Every entry for one row, oldest first, for a record's own history view (a grant's sign-offs). */
    @Transactional(readOnly = true)
    public List<AuditLogResponseDto> listHistory(final String entityType, final int entityId) {
        return toResponseDtos(auditLogRepository.findByEntityTypeAndEntityIdOrderByIdAsc(entityType, entityId));
    }

    /** The original CREATE entry for a stored row, used to recover its field-record author on replay. */
    @Transactional(readOnly = true)
    public AuditLogResponseDto getCreationLog(final String entityType, final int entityId) {
        return auditLogRepository.findFirstByEntityTypeAndEntityIdAndActionOrderByIdAsc(
                        entityType, entityId, AuditAction.CREATE)
                .map(auditLog -> toResponseDtos(List.of(auditLog)).getFirst())
                .orElseThrow(() -> new NotFoundException(UserMessages.NOT_FOUND));
    }

    /** The original CREATE entry of each row that has one, by row id, for a list of field records. */
    @Transactional(readOnly = true)
    public Map<Integer, AuditLogResponseDto> findCreationLogs(final String entityType, final Collection<Integer> entityIds) {
        if (entityIds.isEmpty()) return Map.of();
        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdInAndActionOrderByIdAsc(entityType, entityIds, AuditAction.CREATE);
        Map<Integer, AuditLogResponseDto> firstByRow = new HashMap<>();
        // Logs come oldest first, so keeping the first one per row keeps the original CREATE.
        toResponseDtos(logs).forEach(log -> firstByRow.putIfAbsent(log.getEntityId(), log));
        return firstByRow;
    }

    private Specification<AuditLog> buildSpecification(final AuditLogFiltersDto filters) {
        Set<Integer> actorsMatchingSearch = filters.getSearch() == null ? Set.of() : userDirectoryService.findUserIdsByName(filters.getSearch());

        return (auditLog, query, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filters.getSource() != null) conditions.add(criteria.equal(auditLog.get("source"), filters.getSource()));
            if (filters.getModule() != null) conditions.add(criteria.equal(auditLog.get("entityType"), filters.getModule()));
            if (filters.getAction() != null) conditions.add(criteria.equal(auditLog.get("action"), filters.getAction()));
            if (filters.getPerformedBy() != null) conditions.add(criteria.equal(auditLog.get("performedBy"), filters.getPerformedBy()));
            if (filters.getTargetId() != null) conditions.add(criteria.equal(auditLog.get("entityId"), filters.getTargetId()));
            if (filters.getFrom() != null) {
                conditions.add(criteria.greaterThanOrEqualTo(auditLog.get("performedAt"), filters.getFrom().atStartOfDay(NAIROBI).toInstant()));
            }
            if (filters.getTo() != null) {
                conditions.add(criteria.lessThan(auditLog.get("performedAt"), filters.getTo().plusDays(1).atStartOfDay(NAIROBI).toInstant()));
            }
            if (filters.getSearch() != null) {
                String searchPattern = "%" + filters.getSearch().toLowerCase(Locale.ROOT) + "%";
                List<Predicate> searchMatches = new ArrayList<>(List.of(
                        criteria.like(criteria.lower(auditLog.get("entityType")), searchPattern),
                        criteria.like(criteria.lower(auditLog.get("action").as(String.class)), searchPattern),
                        criteria.like(criteria.lower(auditLog.get("endpoint")), searchPattern),
                        criteria.like(criteria.lower(auditLog.get("eventName")), searchPattern)));
                if (filters.getSearch().matches(WHOLE_NUMBER)) {
                    searchMatches.add(criteria.equal(auditLog.get("entityId"), Integer.parseInt(filters.getSearch())));
                }
                if (!actorsMatchingSearch.isEmpty()) {
                    searchMatches.add(auditLog.get("performedBy").in(actorsMatchingSearch));
                }
                conditions.add(criteria.or(searchMatches.toArray(Predicate[]::new)));
            }
            return criteria.and(conditions.toArray(Predicate[]::new));
        };
    }

    private List<AuditLogResponseDto> toResponseDtos(final List<AuditLog> auditLogs) {
        Map<Integer, String> actorNames = userDirectoryService.findFullNames(auditLogs.stream().map(AuditLog::getPerformedBy).filter(Objects::nonNull).toList());
        return auditLogs.stream().map(auditLog -> auditLogMapper.toDto(auditLog, actorNames.get(auditLog.getPerformedBy()))).toList();
    }
}
