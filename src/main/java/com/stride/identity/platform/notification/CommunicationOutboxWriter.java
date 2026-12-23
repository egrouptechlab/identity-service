package com.stride.identity.platform.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.stride.identity.shared.util.DbTime;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records a communication request in the caller's database transaction, or in its own when the
 * caller has none, and publishes it once that transaction commits.
 */
@Component
@Transactional
@RequiredArgsConstructor
public class CommunicationOutboxWriter {
    private final CommunicationOutboxRepository communicationOutboxRepository;
    private final ApplicationEventPublisher events;
    private final ObjectMapper json;
    private final Clock clock;
    private final CommunicationSettings settings;

    public void requestEmail(String reference, String email, String message) {
        queue(reference, new CommunicationMessage.Envelope(null, email, message, "Email"));
    }

    /** By SMS when a phone number is on file, otherwise by email. */
    public void requestSmsOrEmail(String reference, String mobileNumber, String email, String message) {
        if (mobileNumber != null && !mobileNumber.isBlank()) {
            requestSms(reference, mobileNumber, message);
        } else {
            requestEmail(reference, email, message);
        }
    }

    public void requestSms(String reference, String mobileNumber, String message) {
        queue(reference, new CommunicationMessage.Envelope(mobileNumber, null, message, "SMS"));
    }

    private void queue(String reference, CommunicationMessage.Envelope envelope) {
        CommunicationMessage payload = new CommunicationMessage(settings.getSenderName(), reference, List.of(envelope));
        CommunicationOutboxEvent row = new CommunicationOutboxEvent();
        row.setEventId(UUID.randomUUID().toString());
        row.setEventType("communication.requested");
        row.setCreatedAt(DbTime.now(clock));
        row.setUpdatedAt(row.getCreatedAt());
        row.setNextAttemptAt(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).plusSeconds(30));
        try {
            row.setPayload(json.writeValueAsString(payload));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Communication payload serialization failed", error);
        }
        // CommunicationOutboxPublisher sends it once this transaction commits.
        events.publishEvent(communicationOutboxRepository.saveAndFlush(row));
    }
}
