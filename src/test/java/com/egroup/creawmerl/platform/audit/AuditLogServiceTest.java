package com.egroup.creawmerl.platform.audit;

import com.egroup.creawmerl.platform.audit.dto.AuditLogFiltersDto;
import com.egroup.creawmerl.platform.audit.dto.AuditLogResponseDto;
import com.egroup.creawmerl.platform.audit.mapper.AuditLogMapper;
import com.egroup.creawmerl.platform.audit.model.AuditLog;
import com.egroup.creawmerl.platform.audit.repository.AuditLogRepository;
import com.egroup.creawmerl.platform.audit.service.AuditLogService;
import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.shared.dto.PaginatedResponseDto;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.platform.usermanagement.service.user.UserDirectoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Reading the audit log. The filter predicates are built as a JPA Specification, which only a real
 * database can evaluate; these tests cover permissions, paging and names around it.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuditLogService: GET /audit-logs")
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;
    @Mock
    private UserDirectoryService userDirectoryService;

    private AuditLogService service;

    @BeforeEach
    void setUp() {
        service = new AuditLogService(auditLogRepository, userDirectoryService, new AuditLogMapper());
    }

    private static AuditLog log(final int id, final AuditAction action, final Integer performedBy) {
        AuditLog log = new AuditLog();
        log.setId(id);
        log.setEntityType("referral");
        log.setEntityId(12);
        log.setAction(action);
        log.setPerformedBy(performedBy);
        log.setPerformedAt(Instant.parse("2026-09-30T10:12:44Z"));
        log.setInputPayload("{\"status\":\"ACCEPTED\",\"notes\":\"left the area\"}");
        return log;
    }

    private static AuditLogFiltersDto filters(final LocalDate from, final LocalDate to) {
        return new AuditLogFiltersDto(null, null, null, null, null, null, null, null, from, to, null, null);
    }

    @Test
    @DisplayName("newest first, 25 per page by default, actor names resolved and payloads returned as stored")
    @SuppressWarnings("unchecked")
    void list() {
        when(auditLogRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(log(90, AuditAction.UPDATE, 4))));
        when(userDirectoryService.findFullNames(List.of(4))).thenReturn(Map.of(4, "Judy Mwangi"));

        PaginatedResponseDto<AuditLogResponseDto> page = service.listLogs(filters(null, null));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(auditLogRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(25);
        assertThat(pageable.getValue().getSort().getOrderFor("performedAt").getDirection()).isEqualTo(Sort.Direction.DESC);
        AuditLogResponseDto row = page.items().getFirst();
        assertThat(row.getPerformedByName()).isEqualTo("Judy Mwangi");
        assertThat(row.getInputPayload()).contains("ACCEPTED", "left the area").doesNotContain("REDACTED");
    }

    @Test
    @DisplayName("a start date after the end date is 422")
    void dateOrder() {
        assertThatThrownBy(() -> service.listLogs(filters(LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 1)))).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("?id= returns one entry, including reveals; a missing one is 404")
    void single() {
        when(auditLogRepository.findById(90)).thenReturn(Optional.of(log(90, AuditAction.UPDATE, null)));
        when(auditLogRepository.findById(91)).thenReturn(Optional.of(log(91, AuditAction.REVEAL, 4)));
        when(userDirectoryService.findFullNames(any())).thenReturn(new HashMap<>());

        assertThat(service.getLog(90).getPerformedByName()).isEqualTo(AuditLogMapper.SYSTEM_ACTOR);
        assertThat(service.getLog(91).getAction()).isEqualTo("REVEAL");
        assertThatThrownBy(() -> service.getLog(92)).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("creation logs for a page of rows: the first CREATE per row by id, rows without one left out, no query for no rows")
    void creationLogs() {
        AuditLog first = log(90, AuditAction.CREATE, 4);
        AuditLog repeat = log(95, AuditAction.CREATE, 5);
        AuditLog other = log(96, AuditAction.CREATE, 4);
        other.setEntityId(13);
        when(auditLogRepository.findByEntityTypeAndEntityIdInAndActionOrderByIdAsc("referral", List.of(12, 13, 14), AuditAction.CREATE))
                .thenReturn(List.of(first, repeat, other));
        when(userDirectoryService.findFullNames(any())).thenReturn(Map.of(4, "Cynthia Chelimo", 5, "Judy Mwangi"));

        Map<Integer, AuditLogResponseDto> logs = service.findCreationLogs("referral", List.of(12, 13, 14));

        assertThat(logs).containsOnlyKeys(12, 13);
        assertThat(logs.get(12).getId()).isEqualTo(90);
        assertThat(logs.get(12).getPerformedByName()).isEqualTo("Cynthia Chelimo");
        assertThat(service.findCreationLogs("referral", List.of())).isEmpty();
        verify(auditLogRepository).findByEntityTypeAndEntityIdInAndActionOrderByIdAsc(any(), any(), any());
    }
}
