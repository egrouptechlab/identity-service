package com.egroup.creawmerl.channels.notification.service;

import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * The {@code local} and {@code dev} profiles' stand-in for a message provider: every send succeeds
 * and is logged (purpose and channel only, never the code or the destination), so sign-in and reset
 * work on a developer machine and the shared development server until a provider exists. Pair it
 * with {@code merl.auth.fixed-code} to know the code.
 */
@Slf4j
@Service
@Profile({"local", "dev"})
public class LocalNotificationService implements NotificationService {

    @Override
    public void sendOtp(final OtpMessage message) {
        log.info("[COMMS][Local] code not sent, no provider in this profile: purpose={}, channel={}", message.purpose(), message.channel());
    }
}
