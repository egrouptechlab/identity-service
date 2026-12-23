package com.stride.identity.platform.notification;

import com.stride.identity.shared.util.DbTime;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies delivery outcomes to outbox rows. A published row stops retrying. A failed row is retried
 * every {@link #RETRY_DELAY} and becomes terminal after {@value #MAX_ATTEMPTS} attempts (about three hours).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CommunicationOutboxState {
    static final int MAX_ATTEMPTS = 36;
    static final Duration RETRY_DELAY = Duration.ofMinutes(5);
    private final CommunicationOutboxRepository communicationOutboxRepository;
    private final Clock clock;

    /** Up to 100 unpublished rows whose next attempt is due and that still have attempts left. */
    @Transactional(readOnly = true)
    public List<CommunicationOutboxEvent> findDue() {
        return communicationOutboxRepository.findDue(MAX_ATTEMPTS, now(), PageRequest.of(0, 100));
    }

    @Transactional
    public void markPublished(Long id) {
        CommunicationOutboxEvent row = communicationOutboxRepository.findById(id).orElseThrow();
        if (row.getPublishedAt() != null) return;
        row.setPublishedAt(now());
        row.setAttemptCount(row.getAttemptCount() + 1);
        row.setNextAttemptAt(null);
        row.setLastError(null);
        row.setUpdatedAt(DbTime.now(clock));
    }

    @Transactional
    public void markFailed(Long id, String reason) {
        CommunicationOutboxEvent row = communicationOutboxRepository.findById(id).orElseThrow();
        if (row.getPublishedAt() != null) return;
        int attempts = row.getAttemptCount() + 1;
        row.setAttemptCount(attempts);
        row.setLastError(reason);
        row.setUpdatedAt(DbTime.now(clock));
        if (attempts >= MAX_ATTEMPTS) {
            row.setNextAttemptAt(null);
            if (attempts == MAX_ATTEMPTS) {
                log.error("[IdentityOutbox][Undelivered] event exhausted retries; repair broker and reset row: eventType={}, eventId={}", row.getEventType(), row.getEventId());
            }
            return;
        }
        row.setNextAttemptAt(now().plus(RETRY_DELAY));
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
