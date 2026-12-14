package com.stride.identity.platform.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies delivery outcomes to outbox rows. A published row stops retrying and loses its message
 * text and contact details: messages carry generated passwords and verification codes, which must
 * not stay readable in the table. A failed row retries with bounded backoff and becomes terminal
 * after {@value #MAX_ATTEMPTS} attempts, keeping its payload so an operator can repair and retry it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommunicationOutboxState {
    static final int MAX_ATTEMPTS = 10;
    /** Envelope fields removed from a published payload; the sender, reference and notification type stay. */
    private static final String[] REDACTED_FIELDS = {"message", "email", "mobileNumber"};

    private final CommunicationOutboxRepository repository;
    private final ObjectMapper json;
    private final Clock clock;

    @Transactional
    public void markPublished(Long id) {
        CommunicationOutboxEvent row = repository.findById(id).orElseThrow();
        if (row.getPublishedAt() != null) return;
        row.setPublishedAt(now());
        row.setAttemptCount(row.getAttemptCount() + 1);
        row.setNextAttemptAt(null);
        row.setLastError(null);
        row.setPayload(redact(row.getPayload()));
    }

    @Transactional
    public void markFailed(Long id, String reason) {
        CommunicationOutboxEvent row = repository.findById(id).orElseThrow();
        if (row.getPublishedAt() != null) return;
        int attempts = row.getAttemptCount() + 1;
        row.setAttemptCount(attempts);
        row.setLastError(reason);
        if (attempts >= MAX_ATTEMPTS) {
            row.setNextAttemptAt(null);
            if (attempts == MAX_ATTEMPTS) {
                log.error("[IdentityOutbox][Undelivered] event exhausted retries; repair broker and reset row: eventType={}, eventId={}",
                        row.getEventType(), row.getEventId());
            }
            return;
        }
        row.setNextAttemptAt(now().plusSeconds(Math.min(3600, 30L << Math.min(attempts - 1, 7))));
    }

    /** The payload with every envelope's message and contact details removed; an unreadable payload is dropped. */
    String redact(final String payload) {
        try {
            JsonNode root = json.readTree(payload);
            JsonNode envelopes = root.path("envelope");
            for (JsonNode envelope : envelopes) {
                if (envelope instanceof ObjectNode fields) {
                    for (String field : REDACTED_FIELDS) {
                        fields.remove(field);
                    }
                }
            }
            return json.writeValueAsString(root);
        } catch (JsonProcessingException | IllegalArgumentException e) {
            log.warn("[IdentityOutbox][Redact] payload unreadable, cleared: cause={}", e.getClass().getSimpleName());
            return "{}";
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
