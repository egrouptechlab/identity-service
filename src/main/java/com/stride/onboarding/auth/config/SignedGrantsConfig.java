package com.stride.onboarding.auth.config;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Signing key for grants sent to Collection and Payout. */
@Configuration
@Getter
@Setter
@ConfigurationProperties(prefix = "stride.auth.signed-grants")
public class SignedGrantsConfig {
    private String privateKey = "";
}
