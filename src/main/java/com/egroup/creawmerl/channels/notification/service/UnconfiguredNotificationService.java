package com.egroup.creawmerl.channels.notification.service;

import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import com.egroup.creawmerl.shared.util.UserMessages;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Stand-in until an SMS/email provider is chosen (an open decision): no message can be delivered,
 * so every send is reported as failed, never as a fake success. Sign-in therefore answers 503
 * until a real provider adapter replaces this bean; password-reset and invitation sends are
 * counted as failures in {@code merl.communication.delivery}. The {@code local} and {@code dev}
 * profiles use {@link LocalNotificationService} instead.
 */
@Slf4j
@Service
@Profile("!local & !dev")
@RequiredArgsConstructor
public class UnconfiguredNotificationService implements NotificationService {

    private final MeterRegistry meterRegistry;

    /** Said once at startup, so a missing provider is seen before the first sign-in fails. */
    @PostConstruct
    void reportMissingProvider() {
        log.error("[COMMS][Startup] no message provider is configured: sign-in codes, invitations and password resets will not be delivered");
    }

    @Override
    public void sendOtp(final OtpMessage message) {
        meterRegistry.counter("merl.communication.delivery",
                "purpose", message.purpose().name(), "channel", message.channel().name(), "outcome", "failed").increment();
        log.error("[COMMS][SendOtp] no message provider is configured, code not delivered: purpose={}, channel={}",
                message.purpose(), message.channel());
        throw new ServiceUnavailableException(UserMessages.DELIVERY_FAILED, new IllegalStateException("No message provider is configured"));
    }
}
