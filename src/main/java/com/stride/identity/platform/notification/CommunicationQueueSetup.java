package com.stride.identity.platform.notification;

import jakarta.annotation.PostConstruct;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Creates, at startup, the communication exchange and queue that {@link CommunicationOutboxPublisher}
 * sends to, but only those that don't exist yet. Mirrors Collection's {@code RabbitBrokerBindingConfig}:
 * anything already on the broker, usually created by Communication Service or another publisher, is
 * left exactly as it is (not re-declared, re-argued or re-bound), so a queue declared with different
 * arguments never fails startup with {@code PRECONDITION_FAILED}.
 *
 * <p>A queue created here gets its dead-letter exchange and queue, named after it the way Collection
 * and Payout name theirs ({@code <queue>.dlx}, {@code <queue>.dlq}, {@code <queue>.dlx-key}).</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CommunicationQueueSetup {

    private static final String DEAD_LETTER_EXCHANGE_ARG = "x-dead-letter-exchange";
    private static final String DEAD_LETTER_ROUTING_KEY_ARG = "x-dead-letter-routing-key";

    private final AmqpAdmin rabbitAdmin;
    private final RabbitTemplate rabbitTemplate;
    private final CommunicationSettings settings;

    @PostConstruct
    void createMissingQueueOnStartup() {
        DirectExchange exchange = new DirectExchange(settings.getExchange());
        declareExchangeIfMissing(exchange);
        if (queueExists(settings.getQueue())) {
            log.info("[RabbitMQ][Setup] queue already exists, left as is: queue={}", settings.getQueue());
            return;
        }
        createDeadLetterQueue();
        createMainQueueBoundToExchange(exchange);
    }

    /** Where a message lands once Communication Service gives up on it. */
    private void createDeadLetterQueue() {
        DirectExchange deadLetterExchange = new DirectExchange(deadLetterExchangeName());
        declareExchangeIfMissing(deadLetterExchange);
        if (queueExists(deadLetterQueueName())) {
            log.info("[RabbitMQ][Setup] dead-letter queue already exists, left as is: queue={}", deadLetterQueueName());
            return;
        }
        Queue deadLetterQueue = new Queue(deadLetterQueueName(), true);
        rabbitAdmin.declareQueue(deadLetterQueue);
        rabbitAdmin.declareBinding(BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(deadLetterRoutingKey()));
        log.info("[RabbitMQ][Setup] dead-letter queue created: queue={}, exchange={}",
                deadLetterQueue.getName(), deadLetterExchange.getName());
    }

    /** The queue Communication Service reads from, wired to the dead-letter queue created above. */
    private void createMainQueueBoundToExchange(final DirectExchange exchange) {
        Map<String, Object> deadLetterArgs = Map.of(
                DEAD_LETTER_EXCHANGE_ARG, deadLetterExchangeName(),
                DEAD_LETTER_ROUTING_KEY_ARG, deadLetterRoutingKey());
        Queue queue = new Queue(settings.getQueue(), true, false, false, deadLetterArgs);
        rabbitAdmin.declareQueue(queue);
        rabbitAdmin.declareBinding(BindingBuilder.bind(queue).to(exchange).with(settings.getRoutingKey()));
        log.info("[RabbitMQ][Setup] queue created and bound: queue={}, exchange={}, routingKey={}, deadLetterQueue={}",
                settings.getQueue(), exchange.getName(), settings.getRoutingKey(), deadLetterQueueName());
    }

    private void declareExchangeIfMissing(final DirectExchange exchange) {
        if (exchangeExists(exchange.getName())) {
            log.info("[RabbitMQ][Setup] exchange already exists, left as is: exchange={}", exchange.getName());
            return;
        }
        rabbitAdmin.declareExchange(exchange);
        log.info("[RabbitMQ][Setup] exchange created: exchange={}", exchange.getName());
    }

    /** A passive declare: never creates or changes the queue. */
    private boolean queueExists(final String name) {
        return rabbitAdmin.getQueueInfo(name) != null;
    }

    /**
     * A passive declare on its own channel: the broker closes the channel when the exchange is
     * missing ({@code NOT_FOUND}), which is the "doesn't exist" answer, not a startup failure.
     */
    private boolean exchangeExists(final String name) {
        try {
            rabbitTemplate.execute(channel -> channel.exchangeDeclarePassive(name));
            return true;
        } catch (AmqpException notFound) {
            return false;
        }
    }

    private String deadLetterExchangeName() {
        return settings.getQueue() + ".dlx";
    }

    private String deadLetterQueueName() {
        return settings.getQueue() + ".dlq";
    }

    private String deadLetterRoutingKey() {
        return settings.getQueue() + ".dlx-key";
    }
}
