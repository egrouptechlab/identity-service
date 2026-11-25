package com.egroup.creawmerl.shared.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Request logging thresholds under {@code merl.logging}. */
@Configuration
@Getter
@Setter
@ConfigurationProperties(prefix = "merl.logging")
public class LoggingConfig {
    private long slowRequestMs = 2000;
}
