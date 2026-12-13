package com.stride.identity.platform.notification;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies transactional delivery outcomes to outbox rows. Confirmed rows stop retrying; failed
 * rows receive bounded backoff and become terminal after the configured attempt limit.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommunicationOutboxState {
    private static final int MAX_ATTEMPTS = 10;
    private final CommunicationOutboxRepository repository;
    private final Clock clock;

    @Transactional
    public void confirmed(Long id) {
        CommunicationOutboxEvent row = repository.findById(id).orElseThrow();
        if (row.getPublishedAt() != null) return;
        row.setPublishedAt(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC));
        row.setAttemptCount(row.getAttemptCount() + 1);
        row.setNextAttemptAt(null);
        row.setLastError(null);
    }

    @Transactional
    public void failed(Long id, String reason) {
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
        row.setNextAttemptAt(LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
                .plusSeconds(Math.min(3600, 30L << Math.min(attempts - 1, 7))));
    }
}
