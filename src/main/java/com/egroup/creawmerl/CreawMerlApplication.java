package com.egroup.creawmerl;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

import java.time.Clock;

// scanBasePackages also covers com.stride.onboarding: the onboarding backend being built under
// module brief 00-foundation, a sibling of this package, not a sub-package of it. Remove this
// override once foundation part 8 removes com.egroup.creawmerl and moves this class (or an
// equivalent) under com.stride.onboarding itself.
@SpringBootApplication(scanBasePackages = {"com.egroup.creawmerl", "com.stride.onboarding"})
@ConfigurationPropertiesScan(basePackages = {"com.egroup.creawmerl", "com.stride.onboarding"})
public class CreawMerlApplication {

	public static void main(String[] args) {
		SpringApplication.run(CreawMerlApplication.class, args);
	}

	/**
	 * The platform clock, UTC. Services take it instead of calling {@code Instant.now()}, so tests
	 * can move time to check expiry rules (tokens, codes, lockouts).
	 */
	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}
}
