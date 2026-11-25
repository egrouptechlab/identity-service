package com.egroup.creawmerl.channels.notification;

import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.channels.notification.service.UnconfiguredNotificationService;
import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
@DisplayName("UnconfiguredNotificationService: no provider means a reported failure, never a fake success")
class UnconfiguredNotificationServiceTest {

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final UnconfiguredNotificationService service = new UnconfiguredNotificationService(meters);
    private final OtpMessage message = new OtpMessage(new OtpMessage.Recipient("0711203344", null), OtpMessage.Channel.SMS,
            "482913", OtpMessage.OtpPurpose.SIGN_IN, Duration.ofMinutes(10));

    @Test
    @DisplayName("a direct send fails with 503, logging neither the code nor the number")
    void directSendFails(final CapturedOutput output) {
        assertThatThrownBy(() -> service.sendOtp(message)).isInstanceOf(ServiceUnavailableException.class);
        assertThat(output.getAll()).doesNotContain("482913", "0711203344");
    }

    @Test
    @DisplayName("an after-commit send doesn't throw, but is counted as failed for monitoring")
    void afterCommitSendCounted() {
        assertThatCode(() -> service.sendOtpAfterCommit(message)).doesNotThrowAnyException();
        assertThat(meters.counter("merl.communication.delivery", "purpose", "SIGN_IN", "channel", "SMS", "outcome", "failed").count()).isEqualTo(1);
    }
}
