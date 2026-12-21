package com.stride.identity.platform.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommunicationOutboxWriterTest {
    @Mock
    CommunicationOutboxRepository repository;
    @Mock
    ApplicationEventPublisher events;

    @Test
    void storesCollectionCompatibleEmailAndAnnouncesTheSavedRow() throws Exception {
        var writer = new CommunicationOutboxWriter(repository, events, new ObjectMapper(),
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC), new CommunicationSettings());
        when(repository.saveAndFlush(any())).thenAnswer(call -> {
            CommunicationOutboxEvent event = call.getArgument(0);
            event.setId(5L);
            return event;
        });

        writer.requestEmail("customer-registration:42", "ann@example.com", "secret code");
        ArgumentCaptor<CommunicationOutboxEvent> saved = ArgumentCaptor.forClass(CommunicationOutboxEvent.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEventType()).isEqualTo("communication.requested");
        var data = new ObjectMapper().readTree(saved.getValue().getPayload());
        assertThat(data.path("referenceNumber").asText()).isEqualTo("customer-registration:42");
        assertThat(data.path("senderName").asText()).isEqualTo("Stride Pay");
        assertThat(data.path("envelope").get(0).path("notificationType").asText()).isEqualTo("Email");
        assertThat(data.path("envelope").get(0).path("email").asText()).isEqualTo("ann@example.com");
        verify(events).publishEvent(saved.getValue());
    }

    @Test
    void storesCollectionCompatibleSms() throws Exception {
        var writer = new CommunicationOutboxWriter(repository, events, new ObjectMapper(),
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC), new CommunicationSettings());
        when(repository.saveAndFlush(any())).thenAnswer(call -> {
            CommunicationOutboxEvent event = call.getArgument(0);
            event.setId(7L);
            return event;
        });

        writer.requestSms("merchant-user-credentials:42", "254700000000", "your temporary password");
        ArgumentCaptor<CommunicationOutboxEvent> saved = ArgumentCaptor.forClass(CommunicationOutboxEvent.class);
        verify(repository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getEventType()).isEqualTo("communication.requested");
        var data = new ObjectMapper().readTree(saved.getValue().getPayload());
        assertThat(data.path("referenceNumber").asText()).isEqualTo("merchant-user-credentials:42");
        assertThat(data.path("envelope").get(0).path("notificationType").asText()).isEqualTo("SMS");
        assertThat(data.path("envelope").get(0).path("mobileNumber").asText()).isEqualTo("254700000000");
        assertThat(data.path("envelope").get(0).path("email").isNull()).isTrue();
        verify(events).publishEvent(saved.getValue());
    }
}
