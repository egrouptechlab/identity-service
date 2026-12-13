package com.stride.identity.platform.notification;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Loads and updates communication outbox events. */
public interface CommunicationOutboxRepository extends JpaRepository<CommunicationOutboxEvent, Long> {
    @Query("select e from CommunicationOutboxEvent e where e.publishedAt is null and e.attemptCount < :maxAttempts "
            + "and e.nextAttemptAt <= :now order by e.id")
    List<CommunicationOutboxEvent> findDue(int maxAttempts, LocalDateTime now, Pageable page);
}
