package com.stride.identity.platform.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Publishes committed outbox rows to RabbitMQ: right after commit, and again from a timed sweep for
 * rows still unpublished. A row counts as published only on a positive broker confirm of a routed message.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CommunicationOutboxPublisher {
    private final RabbitTemplate rabbit;
    private final CommunicationOutboxRepository repository;
    private final CommunicationOutboxState state;
    private final ObjectMapper json;
    private final Clock clock;
    private final AtomicBoolean sweeping = new AtomicBoolean();
    @Value("${stride.communication.exchange}") private String exchange;
    @Value("${stride.communication.routing-key:communication.requested}") private String routingKey;

    @Async
    public void publish(Long id) { repository.findById(id).ifPresent(this::deliver); }

    @Scheduled(fixedDelayString = "${stride.communication.outbox-poll-ms:30000}")
    public void publishPending() {
        if (!sweeping.compareAndSet(false, true)) return;
        try {
            repository.findDue(10, LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC), PageRequest.of(0, 100))
                    .forEach(this::deliver);
        } finally {
            sweeping.set(false);
        }
    }

    private void deliver(CommunicationOutboxEvent row) {
        if (row.getPublishedAt() != null) return;
        try {
            ObjectNode envelope = json.createObjectNode();
            envelope.put("eventId", row.getEventId());
            envelope.put("event", row.getEventType());
            envelope.putObject("payload").set("data", json.readTree(row.getPayload()));
            MessageProperties properties = new MessageProperties();
            properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            properties.setContentEncoding(StandardCharsets.UTF_8.name());
            properties.setMessageId(row.getEventId());
            properties.setHeader("event_type", row.getEventType());
            properties.setHeader("event_id", row.getEventId());
            CorrelationData correlation = new CorrelationData(row.getEventId());
            rabbit.send(exchange, routingKey, new Message(json.writeValueAsBytes(envelope), properties), correlation);
            if (!correlation.getFuture().get(5, TimeUnit.SECONDS).isAck() || correlation.getReturned() != null) {
                state.markFailed(row.getId(), "broker did not confirm a routed message");
                log.warn("[IdentityOutbox][Publish] broker did not confirm a routed message: eventId={}, eventType={}",
                        row.getEventId(), row.getEventType());
                return;
            }
            state.markPublished(row.getId());
            log.debug("[IdentityOutbox][Publish] published: eventId={}, eventType={}", row.getEventId(), row.getEventType());
        } catch (Exception error) {
            state.markFailed(row.getId(), error.getClass().getSimpleName());
            log.error("[IdentityOutbox][Publish] delivery failed: eventId={}, errorType={}",
                    row.getEventId(), error.getClass().getSimpleName());
        }
    }
}
