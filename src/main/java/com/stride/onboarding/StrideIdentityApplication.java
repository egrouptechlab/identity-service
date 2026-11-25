package com.stride.onboarding;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import java.time.Clock;

/** Identity service runtime for merchant onboarding. */
@SpringBootApplication
@ConfigurationPropertiesScan
public class StrideIdentityApplication {
    public static void main(String[] args) {
        SpringApplication.run(StrideIdentityApplication.class, args);
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
