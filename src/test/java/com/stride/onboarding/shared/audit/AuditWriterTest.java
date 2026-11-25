package com.stride.onboarding.shared.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.onboarding.shared.dto.AuditEntry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Tests the transactional audit write and actor context behavior. */
@ExtendWith(MockitoExtension.class)
class AuditWriterTest {
    private static final Instant NOW = Instant.parse("2026-11-18T08:00:00Z");

    @Mock AuditLogRepository auditLogs;
    private AuditWriter writer;

    @BeforeEach
    void setUp() {
        writer = new AuditWriter(auditLogs, new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void writesTheAuditRowInTheCallersTransaction() throws Exception {
        Transactional transaction = AuditWriter.class.getMethod("record", AuditEntry.class).getAnnotation(Transactional.class);
        assertThat(transaction.propagation()).isEqualTo(Propagation.MANDATORY);

        writer.record(AuditEntry.builder().action(AuditAction.MERCHANT_CREATED).entityType("organisation")
                .entityId(3L).newValues(Map.of("status", "PENDING")).build());

        AuditLog row = savedRow();
        assertThat(row.getAction()).isEqualTo("MERCHANT_CREATED");
        assertThat(row.getEntityId()).isEqualTo(3L);
        assertThat(row.getNewValues().get("status").asText()).isEqualTo("PENDING");
        assertThat(row.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void usesTheBoundActorAndRequestDetails() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/merchants");
        request.setRemoteAddr("10.0.0.5");
        request.addHeader("User-Agent", "portal/1.0");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        ScopedValue.where(AuditContext.CURRENT, new AuditContext(9L))
                .run(() -> writer.record(AuditEntry.builder().action(AuditAction.MERCHANT_CREATED).build()));

        AuditLog row = savedRow();
        assertThat(row.getUserAccountId()).isEqualTo(9L);
        assertThat(row.getIpAddress()).isEqualTo("10.0.0.5");
        assertThat(row.getUserAgent()).isEqualTo("portal/1.0");
    }

    @Test
    void propagatesAFlushFailureSoTheBusinessWriteRollsBack() {
        when(auditLogs.saveAndFlush(org.mockito.ArgumentMatchers.any(AuditLog.class)))
                .thenThrow(new DataAccessResourceFailureException("connection reset"));

        assertThatThrownBy(() -> writer.record(AuditEntry.builder().action(AuditAction.MERCHANT_CREATED).build()))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }

    private AuditLog savedRow() {
        ArgumentCaptor<AuditLog> capture = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogs).saveAndFlush(capture.capture());
        return capture.getValue();
    }
}
