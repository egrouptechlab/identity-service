package com.stride.identity.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.platform.accesscontrol.Permissions;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.account.ApiClient;
import com.stride.identity.platform.account.ApiClientRepository;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.audit.AuditLogRepository;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuditLogService: GET /audit-logs -- paging, names, totals, validation")
class AuditLogServiceTest {

    /** 2026-12-13 10:00 in Nairobi (UTC+3). */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T07:00:00Z"), ZoneOffset.UTC);

    @Mock AuditLogRepository auditLogs;
    @Mock AccountDirectory accountDirectory;
    @Mock ApiClientRepository apiClients;
    @Mock OrganisationRepository organisations;

    AuditLogService service;

    @BeforeEach
    void setUp() {
        service = new AuditLogService(auditLogs, accountDirectory, apiClients, organisations, CLOCK);
    }

    private static AuditLogFilter.AuditLogFilterBuilder<?, ?> query() {
        return AuditLogFilter.builder().page(1).pageSize(25);
    }

    private static AuditLog row(long id, Long userId, Long clientId, Long organisationId, String action) {
        AuditLog row = new AuditLog();
        row.setId(id);
        row.setUserAccountId(userId);
        row.setApiClientId(clientId);
        row.setOrganisationId(organisationId);
        row.setAction(action);
        row.setEntityType("organisation");
        row.setEntityId(organisationId);
        row.setNewValues(new ObjectMapper().createObjectNode().put("status", "ACTIVE"));
        row.setCreatedAt(Instant.parse("2026-12-12T09:00:00Z"));
        return row;
    }

    private static void set(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    @DisplayName("each row carries the actor, API client and merchant names, its actor type and its values as stored")
    void resolvesNamesOncePerPage() throws Exception {
        AuditLog byUser = row(1L, 7L, null, 40L, "MERCHANT_CREATED");
        AuditLog byClient = row(2L, null, 9L, 40L, "API_CLIENT_CHANGED");
        AuditLog bySystem = row(3L, null, null, null, "REFERENCE_DELIVERY_REQUESTED");
        when(auditLogs.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(byUser, byClient, bySystem), PageRequest.of(0, 25), 3));
        when(accountDirectory.fullNames(any())).thenReturn(Map.of(7L, "Ann Officer"));
        ApiClient client = new ApiClient();
        set(client, "id", 9L);
        client.setName("Checkout");
        when(apiClients.findAllById(List.of(9L))).thenReturn(List.of(client));
        Organisation merchant = new Organisation();
        set(merchant, "id", 40L);
        merchant.setTradingName("Acme Traders");
        when(organisations.findAllById(List.of(40L))).thenReturn(List.of(merchant));

        PagedResponse<AuditLogResponse> page = service.list(query().build());

        assertThat(page.items()).extracting(AuditLogResponse::getActorType).containsExactly("USER", "API_CLIENT", "SYSTEM");
        assertThat(page.items().get(0).getUserName()).isEqualTo("Ann Officer");
        assertThat(page.items().get(1).getApiClientName()).isEqualTo("Checkout");
        assertThat(page.items().get(0).getOrganisationName()).isEqualTo("Acme Traders");
        assertThat(page.items().get(0).getNewValues().get("status").asText()).isEqualTo("ACTIVE");
        assertThat(page.totalItems()).isEqualTo(3);
    }

    @Test
    @DisplayName("totals count the whole log, today and the last seven days in Nairobi time")
    void totalsUseNairobiDays() {
        when(auditLogs.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));
        when(auditLogs.count()).thenReturn(50L);
        when(auditLogs.countByCreatedAtGreaterThanEqual(Instant.parse("2026-12-12T21:00:00Z"))).thenReturn(4L);
        when(auditLogs.countByCreatedAtGreaterThanEqual(Instant.parse("2026-12-06T21:00:00Z"))).thenReturn(20L);
        AuditLogService.GROUPS.forEach((key, actions) -> when(auditLogs.countByCreatedAtGreaterThanEqualAndActionIn(
                Instant.parse("2026-12-06T21:00:00Z"), actions)).thenReturn(key.equals("apiClientEvents") ? 3L : 0L));

        PagedResponse<AuditLogResponse> page = service.list(query().build());

        assertThat(page.totals()).containsOnly(entry("all", 50L), entry("today", 4L), entry("last7Days", 20L),
                entry("accessChanges", 0L), entry("apiClientEvents", 3L), entry("merchantChanges", 0L));
        verify(accountDirectory, never()).fullNames(any());
    }

    @Test
    @DisplayName("newest first by default, with id as the tie-breaker; action:asc sorts by action")
    void sortsByTheRequestedField() {
        when(auditLogs.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);

        service.list(query().build());
        service.list(query().sort("action:asc").build());

        verify(auditLogs, org.mockito.Mockito.times(2)).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getAllValues().get(0).getSort())
                .isEqualTo(Sort.by("createdAt").descending().and(Sort.by(Sort.Direction.DESC, "id")));
        assertThat(pageable.getAllValues().get(1).getSort().getOrderFor("action").isAscending()).isTrue();
    }

    @Test
    @DisplayName("an unknown sort, a page size over 100 or a start after the end is a 422 before any query")
    void rejectsBadQueries() {
        assertThatThrownBy(() -> service.list(query().sort("user_agent:asc").build()))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.list(query().pageSize(101).build()))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> service.list(query().from(Instant.parse("2026-12-12T00:00:00Z"))
                .to(Instant.parse("2026-12-11T00:00:00Z")).build()))
                .isInstanceOf(ValidationException.class);
        verify(auditLogs, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    @DisplayName("one entry by id, or 404")
    void getsOneEntry() {
        when(auditLogs.findById(5L)).thenReturn(Optional.of(row(5L, null, null, null, "STAFF_CREATED")));
        when(auditLogs.findById(6L)).thenReturn(Optional.empty());

        assertThat(service.get(5L).getAction()).isEqualTo("STAFF_CREATED");
        assertThatThrownBy(() -> service.get(6L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("the options list every audit action and entity type")
    void listsFilterOptions() {
        AuditLogOptionsResponse options = service.options();

        assertThat(options.getActions()).contains("MERCHANT_CREATED", "STAFF_CREATED", "KYB_APPROVED").isSorted();
        assertThat(options.getEntityTypes()).contains("organisation", "user_account");
    }

    @Test
    @DisplayName("every audit route requires psp.audit.view")
    void everyRouteRequiresAuditView() {
        List<Method> routes = Arrays.stream(AuditLogController.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(GetMapping.class)).toList();

        assertThat(routes).hasSize(3);
        assertThat(routes).allSatisfy(route -> assertThat(route.getAnnotation(PreAuthorize.class).value())
                .isEqualTo(Permissions.CAN_VIEW_AUDIT));
        assertThat(Permissions.CAN_VIEW_AUDIT).isEqualTo("hasAuthority('psp.audit.view')");
    }
}
