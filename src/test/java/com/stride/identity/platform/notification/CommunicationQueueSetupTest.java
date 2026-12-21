package com.stride.identity.platform.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpIOException;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

@ExtendWith(MockitoExtension.class)
class CommunicationQueueSetupTest {

    private static final String QUEUE = "local.communication.requests.v1";

    @Mock
    AmqpAdmin rabbitAdmin;
    @Mock
    RabbitTemplate rabbitTemplate;

    CommunicationQueueSetup setup;

    @BeforeEach
    void setUp() {
        CommunicationSettings settings = new CommunicationSettings();
        settings.setExchange("local.communication");
        settings.setQueue(QUEUE);
        setup = new CommunicationQueueSetup(rabbitAdmin, rabbitTemplate, settings);
    }

    @Test
    void createsTheMissingQueueWithItsDeadLetterQueueAndBindsIt() {
        when(rabbitTemplate.execute(any())).thenThrow(new AmqpIOException(new IOException("NOT_FOUND")));

        setup.createMissingQueueOnStartup();

        ArgumentCaptor<Queue> queues = ArgumentCaptor.forClass(Queue.class);
        verify(rabbitAdmin, times(2)).declareQueue(queues.capture());
        assertThat(queues.getAllValues()).extracting(Queue::getName).containsExactly(QUEUE + ".dlq", QUEUE);
        assertThat(queues.getAllValues().get(1).getArguments())
                .containsEntry("x-dead-letter-exchange", QUEUE + ".dlx")
                .containsEntry("x-dead-letter-routing-key", QUEUE + ".dlx-key");
        ArgumentCaptor<Binding> bindings = ArgumentCaptor.forClass(Binding.class);
        verify(rabbitAdmin, times(2)).declareBinding(bindings.capture());
        assertThat(bindings.getAllValues().get(1).getExchange()).isEqualTo("local.communication");
        assertThat(bindings.getAllValues().get(1).getRoutingKey()).isEqualTo("communication.requested");
        ArgumentCaptor<Exchange> exchanges = ArgumentCaptor.forClass(Exchange.class);
        verify(rabbitAdmin, times(2)).declareExchange(exchanges.capture());
        assertThat(exchanges.getAllValues()).extracting(Exchange::getName)
                .isEqualTo(List.of("local.communication", QUEUE + ".dlx"));
    }

    @Test
    void leavesAnExistingQueueAsItIs() {
        when(rabbitAdmin.getQueueInfo(QUEUE)).thenReturn(new QueueInformation(QUEUE, 0, 1));

        setup.createMissingQueueOnStartup();

        verify(rabbitAdmin, never()).declareQueue(any());
        verify(rabbitAdmin, never()).declareBinding(any());
        verify(rabbitAdmin, never()).declareExchange(any());
    }
}
