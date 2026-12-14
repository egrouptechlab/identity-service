package com.stride.identity.platform.paymentservice;

import java.net.URI;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Sends Identity-owned data to Collection, Payout or Finance with {@code PUT} on their
 * {@code /internal/identity/...} routes. Every call creates or updates, so sending twice is harmless.
 * The result is a short code; the body and token are never logged.
 */
@Component
@Slf4j
public class PaymentServiceClient {
    public static final String DELIVERED = "DELIVERED";
    public static final String NOT_CONFIGURED = "NOT_CONFIGURED";
    public static final String UNREACHABLE = "UNREACHABLE";
    private static final String TOKEN_HEADER = "X-Identity-Service-Token";

    /** One client for every call, with short timeouts. */
    private final RestClient http = RestClient.builder().requestFactory(timeouts()).build();

    /**
     * @return {@link #DELIVERED}, {@link #NOT_CONFIGURED}, {@link #UNREACHABLE} or {@code HTTP_<status>}
     */
    public String put(PaymentServiceSettings.Endpoint endpoint, String path, Object body) {
        if (!endpoint.isConfigured()) return NOT_CONFIGURED;
        try {
            http.put()
                    .uri(URI.create(endpoint.getBaseUrl().replaceAll("/+$", "") + path))
                    .header(TOKEN_HEADER, endpoint.getToken()).body(body).retrieve().toBodilessEntity();
            return DELIVERED;
        } catch (RestClientResponseException response) {
            log.warn("[PaymentService][Put] request refused: path={}, status={}", path, response.getStatusCode().value());
            return "HTTP_" + response.getStatusCode().value();
        } catch (RestClientException failure) {
            log.warn("[PaymentService][Put] service unreachable: path={}, cause={}", path,
                    failure.getMostSpecificCause().getClass().getSimpleName());
            return UNREACHABLE;
        }
    }

    private static SimpleClientHttpRequestFactory timeouts() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2000);
        requestFactory.setReadTimeout(5000);
        return requestFactory;
    }
}
