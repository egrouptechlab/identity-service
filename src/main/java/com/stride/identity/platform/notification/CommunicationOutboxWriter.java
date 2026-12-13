package com.stride.identity.platform.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Records a communication request in the caller's database transaction. */
@Component
@RequiredArgsConstructor
public class CommunicationOutboxWriter {
    private final CommunicationOutboxRepository repository;
    private final CommunicationOutboxPublisher publisher;
    private final ObjectMapper json;
    private final Clock clock;
    @Value("${stride.communication.sender-name:Stride}") private String senderName;

    public void requestEmail(String reference, String email, String message) {
        queue(reference, new CommunicationMessage.Envelope(null, email, message, "Email"));
    }

    public void requestSms(String reference, String mobileNumber, String message) {
        queue(reference, new CommunicationMessage.Envelope(mobileNumber, null, message, "SMS"));
    }

    private void queue(String reference, CommunicationMessage.Envelope envelope) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Communication request requires a transaction");
        }
        CommunicationMessage payload = new CommunicationMessage(senderName, reference, List.of(envelope));
        CommunicationOutboxEvent row = new CommunicationOutboxEvent();
        row.setEventId(UUID.randomUUID().toString());
        row.setEventType("communication.requested");
        row.setCreatedAt(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        row.setNextAttemptAt(row.getCreatedAt().plusSeconds(30));
        try {
            row.setPayload(json.writeValueAsString(payload));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Communication payload serialization failed", error);
        }
        Long id = repository.saveAndFlush(row).getId();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { publisher.publish(id); }
        });
    }
}
