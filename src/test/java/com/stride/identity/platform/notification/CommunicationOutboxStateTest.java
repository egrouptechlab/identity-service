package com.stride.identity.platform.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(OutputCaptureExtension.class)
class CommunicationOutboxStateTest {
    @Test void terminalFailureStopsRetryAndReportsEvent(CapturedOutput output) {
        CommunicationOutboxRepository repository = mock(CommunicationOutboxRepository.class);
        CommunicationOutboxEvent event = new CommunicationOutboxEvent();
        event.setId(7L);
        event.setEventId("event-7");
        event.setEventType("communication.requested");
        event.setAttemptCount(9);
        when(repository.findById(7L)).thenReturn(Optional.of(event));
        var state = new CommunicationOutboxState(repository, new ObjectMapper(),
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));

        state.markFailed(7L, "broker unavailable");

        assertThat(event.getAttemptCount()).isEqualTo(10);
        assertThat(event.getNextAttemptAt()).isNull();
        assertThat(output).contains("[IdentityOutbox][Undelivered]").contains("event-7");
    }

    @Test void publishedRowKeepsNoPasswordOrContactDetails() {
        CommunicationOutboxRepository repository = mock(CommunicationOutboxRepository.class);
        CommunicationOutboxEvent event = new CommunicationOutboxEvent();
        event.setId(8L);
        event.setPayload("""
                {"senderName":"Stride","referenceNumber":"staff-credentials:8","envelope":[
                {"mobileNumber":"254700000000","email":"ann@example.com","message":"your initial password is Secret-123","notificationType":"Email"}]}
                """);
        when(repository.findById(8L)).thenReturn(Optional.of(event));
        var state = new CommunicationOutboxState(repository, new ObjectMapper(),
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));

        state.markPublished(8L);

        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getPayload()).doesNotContain("Secret-123", "ann@example.com", "254700000000")
                .contains("staff-credentials:8").contains("Email");
    }
}
