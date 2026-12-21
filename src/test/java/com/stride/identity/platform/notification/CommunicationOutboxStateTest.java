package com.stride.identity.platform.notification;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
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
    @Test
    void terminalFailureStopsRetryAndReportsEvent(CapturedOutput output) {
        CommunicationOutboxRepository repository = mock(CommunicationOutboxRepository.class);
        CommunicationOutboxEvent event = new CommunicationOutboxEvent();
        event.setId(7L);
        event.setEventId("event-7");
        event.setEventType("communication.requested");
        event.setAttemptCount(CommunicationOutboxState.MAX_ATTEMPTS - 1);
        when(repository.findById(7L)).thenReturn(Optional.of(event));
        var state = new CommunicationOutboxState(repository,
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));

        state.markFailed(7L, "broker unavailable");

        assertThat(event.getAttemptCount()).isEqualTo(CommunicationOutboxState.MAX_ATTEMPTS);
        assertThat(event.getNextAttemptAt()).isNull();
        assertThat(output).contains("[IdentityOutbox][Undelivered]").contains("event-7");
    }

    @Test
    void failedRowIsRetriedAfterTheFixedDelay() {
        CommunicationOutboxRepository repository = mock(CommunicationOutboxRepository.class);
        CommunicationOutboxEvent event = new CommunicationOutboxEvent();
        event.setId(8L);
        when(repository.findById(8L)).thenReturn(Optional.of(event));
        var state = new CommunicationOutboxState(repository,
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));

        state.markFailed(8L, "broker unavailable");

        assertThat(event.getAttemptCount()).isEqualTo(1);
        assertThat(event.getNextAttemptAt()).isEqualTo(LocalDateTime.parse("2026-12-10T08:05:00"));
    }
}
