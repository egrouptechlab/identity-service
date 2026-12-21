package com.stride.identity.audit;

import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditLogRepository;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.exception.NotFoundException;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import org.springframework.util.StringUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the audit log: rows are filtered by indexed columns and paged in SQL, newest first by
 * default, and returned as stored with the actor, API client and merchant names resolved once per
 * page.
 *
 * <p>{@code totals} are over the whole log, not the filtered set, so the stat tiles stay stable
 * while filtering: {@code all}, {@code today} and {@code last7Days}, with days in
 * {@code Africa/Nairobi}, plus seven-day counts of {@code accessChanges}, {@code apiClientEvents} and
 * {@code merchantChanges}.</p>
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditLogService {

    static final String DEFAULT_SORT = "created_at:desc";
    static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            "created_at", "createdAt",
            "action", "action",
            "id", "id");

    /** Totals over the last seven days for the screen's attention cards, keyed as the response sends them. */
    static final Map<String, List<String>> GROUPS = Map.of(
            "accessChanges", names(AuditAction.STAFF_CREATED, AuditAction.STAFF_STATUS_CHANGED, AuditAction.STAFF_ROLE_ASSIGNED,
                    AuditAction.STAFF_ROLE_REMOVED, AuditAction.STAFF_CREDENTIALS_RESET, AuditAction.MERCHANT_USER_ROLES_CHANGED,
                    AuditAction.MERCHANT_USER_SUSPENDED, AuditAction.MERCHANT_USER_REACTIVATED, AuditAction.MERCHANT_USER_REMOVED),
            "apiClientEvents", names(AuditAction.API_CLIENT_CREATED, AuditAction.API_CLIENT_CHANGED, AuditAction.API_CLIENT_SECRET_ROTATED,
                    AuditAction.API_CLIENT_SUSPENDED, AuditAction.API_CLIENT_REACTIVATED, AuditAction.API_CLIENT_REVOKED),
            "merchantChanges", names(AuditAction.MERCHANT_CREATED, AuditAction.MERCHANT_UPDATED, AuditAction.KYB_APPROVED,
                    AuditAction.KYB_REJECTED));

    private final AuditLogRepository auditLogRepository;
    private final AccountDirectory accountDirectory;
    private final ApiClientRepository apiClientRepository;
    private final OrganisationRepository organisationRepository;
    private final Clock clock;

    public PagedResponse<AuditLogResponse> list(AuditLogFilter filter) {
        filter.validate();
        Page<AuditLog> page = auditLogRepository.findAll(specification(filter), filter.pageable(SORT_PROPERTIES, DEFAULT_SORT));
        return PagedResponse.of(toResponses(page.getContent()), filter.getPage(), filter.getPageSize(), page.getTotalElements(), totals());
    }

    public AuditLogResponse get(long id) {
        return auditLogRepository.findById(id)
                .map(row -> toResponses(List.of(row)).getFirst())
                .orElseThrow(() -> new NotFoundException("Audit entry not found."));
    }

    public AuditLogOptionsResponse options() {
        return AuditLogOptionsResponse.builder()
                .actions(Arrays.stream(AuditAction.values()).map(Enum::name).sorted().toList())
                .entityTypes(AuditEntityType.ALL)
                .build();
    }

    private Map<String, Long> totals() {
        LocalDate today = LocalDate.now(clock.withZone(NAIROBI));
        Map<String, Long> totals = new LinkedHashMap<>();
        totals.put("all", auditLogRepository.count());
        totals.put("today", auditLogRepository.countByCreatedAtGreaterThanEqual(today.atStartOfDay(NAIROBI).toInstant()));
        Instant weekStart = today.minusDays(6).atStartOfDay(NAIROBI).toInstant();
        totals.put("last7Days", auditLogRepository.countByCreatedAtGreaterThanEqual(weekStart));
        GROUPS.forEach((key, actions) -> totals.put(key, auditLogRepository.countByCreatedAtGreaterThanEqualAndActionIn(weekStart, actions)));
        return totals;
    }

    private static Specification<AuditLog> specification(AuditLogFilter filter) {
        return (row, criteriaQuery, criteria) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (filter.getUserAccountId() != null) conditions.add(criteria.equal(row.get("userAccountId"), filter.getUserAccountId()));
            if (filter.getApiClientId() != null) conditions.add(criteria.equal(row.get("apiClientId"), filter.getApiClientId()));
            if (filter.getOrganisationId() != null) conditions.add(criteria.equal(row.get("organisationId"), filter.getOrganisationId()));
            if (StringUtils.hasText(filter.getAction())) conditions.add(criteria.equal(row.get("action"), filter.getAction().trim()));
            if (StringUtils.hasText(filter.getEntityType())) conditions.add(criteria.equal(row.get("entityType"), filter.getEntityType().trim()));
            if (filter.getEntityId() != null) conditions.add(criteria.equal(row.get("entityId"), filter.getEntityId()));
            if (filter.getFrom() != null) conditions.add(criteria.greaterThanOrEqualTo(row.get("createdAt"), filter.getFrom()));
            if (filter.getTo() != null) conditions.add(criteria.lessThan(row.get("createdAt"), filter.getTo()));
            return criteria.and(conditions.toArray(Predicate[]::new));
        };
    }

    private List<AuditLogResponse> toResponses(List<AuditLog> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, String> userNames = accountDirectory.fullNames(rows.stream().map(AuditLog::getUserAccountId).toList());
        Map<Long, String> clientNames = apiClientRepository.findAllById(distinct(rows, AuditLog::getApiClientId)).stream()
                .collect(Collectors.toMap(ApiClient::getId, ApiClient::getName));
        Map<Long, String> merchantNames = organisationRepository.findAllById(distinct(rows, AuditLog::getOrganisationId)).stream()
                .collect(Collectors.toMap(Organisation::getId, Organisation::getTradingName));
        return rows.stream().map(row -> AuditLogResponse.builder()
                        .id(row.getId())
                        .actorType(row.getUserAccountId() != null ? "USER" : row.getApiClientId() != null ? "API_CLIENT" : "SYSTEM")
                        .userAccountId(row.getUserAccountId())
                        .userName(lookup(userNames, row.getUserAccountId()))
                        .apiClientId(row.getApiClientId())
                        .apiClientName(lookup(clientNames, row.getApiClientId()))
                        .organisationId(row.getOrganisationId())
                        .organisationName(lookup(merchantNames, row.getOrganisationId()))
                        .productId(row.getProductId())
                        .channel(row.getChannel())
                        .action(row.getAction())
                        .entityType(row.getEntityType())
                        .entityId(row.getEntityId())
                        .oldValues(row.getOldValues())
                        .newValues(row.getNewValues())
                        .ipAddress(row.getIpAddress())
                        .userAgent(row.getUserAgent())
                        .createdAt(row.getCreatedAt())
                        .build())
                .toList();
    }

    private static List<String> names(AuditAction... actions) {
        return Arrays.stream(actions).map(Enum::name).toList();
    }

    private static List<Long> distinct(List<AuditLog> rows, Function<AuditLog, Long> id) {
        return rows.stream().map(id).filter(Objects::nonNull).distinct().toList();
    }

    private static String lookup(Map<Long, String> names, Long id) {
        return id == null ? null : names.get(id);
    }
}
