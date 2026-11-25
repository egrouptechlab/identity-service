package com.egroup.creawmerl.platform.auth;

import com.egroup.creawmerl.platform.auth.config.AuthProperties;
import com.egroup.creawmerl.platform.auth.service.OneTimeCodeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("OneTimeCodeService: random 6-digit codes; a fixed code only locally and on the development server")
class OneTimeCodeServiceTest {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder(4);

    private static AuthProperties withFixedCode(final String fixedCode) {
        return new AuthProperties(Duration.ofMinutes(30), Duration.ofDays(7), Duration.ofSeconds(10), Duration.ofMinutes(10),
                5, Duration.ofSeconds(30), 5, 5, Duration.ofMinutes(15), Duration.ofMinutes(30), 5,
                Duration.ofSeconds(60), 5, Duration.ofHours(1), fixedCode, 10);
    }

    private static MockEnvironment profile(final String name) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(name);
        return environment;
    }

    @Test
    @DisplayName("without a fixed code, codes are random and 6 digits")
    void randomCodes() {
        OneTimeCodeService codes = new OneTimeCodeService(ENCODER, withFixedCode(null), profile("dev"));
        assertThat(codes.generateCode()).matches("[0-9]{6}");
    }

    @Test
    @DisplayName("the local and dev profiles issue the fixed code")
    void fixedCodeLocally() {
        assertThat(new OneTimeCodeService(ENCODER, withFixedCode("123456"), profile("local")).generateCode()).isEqualTo("123456");
        assertThat(new OneTimeCodeService(ENCODER, withFixedCode("123456"), profile("dev")).generateCode()).isEqualTo("123456");
    }

    @Test
    @DisplayName("a fixed code in prod, or one that isn't 6 digits, stops startup")
    void fixedCodeRefused() {
        assertThatThrownBy(() -> new OneTimeCodeService(ENCODER, withFixedCode("123456"), profile("prod")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("local and dev profiles");
        assertThatThrownBy(() -> new OneTimeCodeService(ENCODER, withFixedCode("1234"), profile("local")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("6 digits");
    }
}
