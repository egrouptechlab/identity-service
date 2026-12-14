package com.stride.identity.platform.paymentservice;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The address of Collection, Payout and Finance, and the token each expects in
 * {@code X-Identity-Service-Token}. Identity sends them its reference data and merchants. A service with
 * a blank address or token is not configured and receives nothing. The property prefix keeps its original
 * name so deployments don't change.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "stride.reference-sync")
public class PaymentServiceSettings {
    private Endpoint collection = new Endpoint();
    private Endpoint payout = new Endpoint();
    private Endpoint finance = new Endpoint();

    @Getter
    @Setter
    public static class Endpoint {
        private String baseUrl = "";
        private String token = "";

        public boolean isConfigured() {
            return baseUrl != null && !baseUrl.isBlank() && token != null && !token.isBlank();
        }
    }
}
