package com.egroup.creawmerl.platform.audit.write;

import com.egroup.creawmerl.shared.model.BaseEntity;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** AuditWriter and AuditEntityListener with the JDBC client mocked: what one audit row holds. */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuditWriter and AuditEntityListener: one row per write, stored in full")
class AuditWriterTest {

    private static final Instant NOW = Instant.parse("2026-10-25T08:00:00Z");

    @Mock
    private JdbcClient jdbcClient;
    @Mock
    private JdbcClient.StatementSpec statement;

    private AuditWriter writer;

    /** An audited row with one text and one sensitive column. */
    @Getter
    @Setter
    static class Row extends BaseEntity {
        private String status2;
        private String phoneNumber;

        @Override
        public String getAuditEntity() {
            return "row";
        }
    }

    @BeforeEach
    void setUp() {
        lenient().when(jdbcClient.sql(anyString())).thenReturn(statement);
        lenient().when(statement.param(anyString(), any())).thenReturn(statement);
        writer = new AuditWriter(jdbcClient, new AuditJson(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    private Map<String, Object> writtenParams() {
        ArgumentCaptor<String> names = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> values = ArgumentCaptor.forClass(Object.class);
        verify(statement, atLeastOnce()).param(names.capture(), values.capture());
        verify(statement).update();
        Map<String, Object> params = new HashMap<>();
        for (int i = 0; i < names.getAllValues().size(); i++) params.put(names.getAllValues().get(i), values.getAllValues().get(i));
        return params;
    }

    @Test
    @DisplayName("must run inside the caller's transaction, so a change never commits without its row")
    void mandatoryTransaction() throws Exception {
        Transactional transactional = AuditWriter.class
                .getMethod("recordChange", String.class, Integer.class, AuditAction.class, Object.class, Object.class)
                .getAnnotation(Transactional.class);
        assertThat(transactional.propagation()).isEqualTo(Propagation.MANDATORY);
    }

    @Test
    @DisplayName("a failed audit insert is rethrown, so the change rolls back with it")
    void failedInsertRethrown() {
        when(statement.update()).thenThrow(new DataAccessResourceFailureException("connection reset"));

        assertThatThrownBy(() -> writer.recordChange("row", 3, AuditAction.UPDATE, null, Map.of("status", "ACTIVE")))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }

    @Test
    @DisplayName("a write outside a request has no source, endpoint or actor, and a UTC timestamp")
    void outsideRequest() {
        writer.recordChange("row", 3, AuditAction.CREATE, null, Map.of("status", "ACTIVE"));

        Map<String, Object> params = writtenParams();
        assertThat(params.get("source")).isNull();
        assertThat(params.get("endpoint")).isNull();
        assertThat(params.get("performedBy")).isNull();
        assertThat(params.get("performedAt")).isEqualTo(LocalDateTime.of(2026, 10, 25, 8, 0));
        assertThat(params.get("action")).isEqualTo("CREATE");
    }

    @Test
    @DisplayName("during a request: source HTTP, the route template, never the concrete path, and the signed-in actor")
    void duringRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/admin/users/42");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/admin/users/{id}");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(7, null, List.of()));

        writer.recordChange("user_role", 42, AuditAction.UPDATE, null, null);

        Map<String, Object> params = writtenParams();
        assertThat(params.get("source")).isEqualTo("HTTP");
        assertThat(params.get("endpoint")).isEqualTo("/admin/users/:id");
        assertThat(params.get("performedBy")).isEqualTo(7);
    }

    @Test
    @DisplayName("an @Auditable operation name replaces the route template, so a channel save reads ussd/session-rating")
    void operationEndpoint() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/channel/feedback");
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, "/channel/feedback");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        ScopedValue.where(AuditContext.CURRENT, new AuditContext(null, null, "ussd/session-rating"))
                .run(() -> writer.recordChange("feedback", 91, AuditAction.CREATE, null, Map.of("status", "ACTIVE")));

        Map<String, Object> params = writtenParams();
        assertThat(params.get("endpoint")).isEqualTo("ussd/session-rating");
        assertThat(params.get("source")).isEqualTo("HTTP");
    }

    @Test
    @DisplayName("the @Auditable payload and actor are used, and payload and states are stored in full, nothing redacted")
    void payloadStoredInFull() {
        ScopedValue.where(AuditContext.CURRENT, new AuditContext(Map.of("phone_number", "0711203344", "status", "ACTIVE"), 9, null))
                .run(() -> writer.recordChange("row", 3, AuditAction.UPDATE, Map.of("notes", "private"), Map.of("status", "INACTIVE")));

        Map<String, Object> params = writtenParams();
        assertThat(params.get("performedBy")).isEqualTo(9);
        assertThat((String) params.get("inputPayload")).contains("0711203344", "ACTIVE").doesNotContain("REDACTED");
        assertThat((String) params.get("previousState")).contains("private");
        assertThat((String) params.get("newState")).contains("INACTIVE");
    }

    @Test
    @DisplayName("the listener records a create with no previous state, and an update with the row as loaded")
    void listener() throws Exception {
        AuditWriter mockWriter = mock(AuditWriter.class);
        AuditEntityListener listener = new AuditEntityListener(mockWriter);
        Row row = new Row();
        row.setId(3);
        row.setStatus2("before");

        listener.recordCreate(row);
        verify(mockWriter).recordChange(eq("row"), eq(3), eq(AuditAction.CREATE), isNull(), any(JsonNode.class));

        row.setStatus2("after");
        listener.recordUpdate(row);
        ArgumentCaptor<Object> previous = ArgumentCaptor.forClass(Object.class);
        verify(mockWriter).recordChange(eq("row"), eq(3), eq(AuditAction.UPDATE), previous.capture(), any(JsonNode.class));
        assertThat(new ObjectMapper().writeValueAsString(previous.getValue())).contains("\"status2\":\"before\"");
    }

    @Test
    @DisplayName("an update that sets is_deleted is a DELETE; restoring a row is an UPDATE")
    void deleteAction() {
        AuditWriter mockWriter = mock(AuditWriter.class);
        AuditEntityListener listener = new AuditEntityListener(mockWriter);
        Row row = new Row();
        row.setId(3);
        listener.rememberLoadedState(row);

        row.setDeleted(true);
        listener.recordUpdate(row);
        verify(mockWriter).recordChange(eq("row"), eq(3), eq(AuditAction.DELETE), any(), any());

        assertThat(AuditAction.forUpdate(true, false)).isEqualTo(AuditAction.UPDATE);
        assertThat(AuditAction.forUpdate(false, false)).isEqualTo(AuditAction.UPDATE);
    }
}
