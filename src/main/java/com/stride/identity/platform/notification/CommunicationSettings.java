package com.stride.identity.platform.notification;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Where communication requests go and who they are from, under {@code stride.communication}: the
 * exchange and routing key Collection and Payout also publish to, the queue Communication Service
 * reads, and the sender name shown on SMS and email.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "stride.communication")
public class CommunicationSettings {
    private String exchange;
    private String routingKey = "communication.requested";
    /** Created at startup with its dead-letter queue when missing ({@link CommunicationQueueSetup}). */
    private String queue;
    private String senderName = "Stride Pay";
}
