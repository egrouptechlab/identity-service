package com.stride.identity.reference;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** REST destinations for UI-triggered reference delivery. Blank settings fail closed per target. */
@Getter
@Setter
@ConfigurationProperties(prefix = "stride.reference-sync")
public class ReferenceSyncProperties {
    private Target collection = new Target();
    private Target payout = new Target();
    private Target finance = new Target();

    @Getter
    @Setter
    public static class Target {
        private String baseUrl = "";
        private String token = "";
    }
}
