package com.stride.identity.reference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.NotFoundException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

@ExtendWith(MockitoExtension.class)
class ReferenceDeliveryServiceTest {
    @Mock JdbcTemplate jdbc;
    @Mock ReferenceDeliveryAudit audit;
    private final AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7L, "family");

    @Test
    void missingCurrencyUsesTheNotFoundContract() {
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<ReferenceCurrencyCopy>>any(), eq("KES")))
                .thenReturn(List.of());

        assertThatThrownBy(() -> service().deliverCurrency("KES", actor))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void partialOutcomesAreReturnedWithTheActingUserAudited() {
        when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<ReferenceCurrencyCopy>>any(), eq("KES")))
                .thenReturn(List.of(new ReferenceCurrencyCopy((short) 1, "KES", "404", "Kenyan shilling", 2)));

        ReferenceDeliveryResult result = service().deliverCurrency("KES", actor);

        assertThat(result.currency()).containsEntry("collection", "NOT_CONFIGURED")
                .containsEntry("payout", "NOT_CONFIGURED")
                .containsEntry("finance", "NOT_CONFIGURED");
        org.mockito.Mockito.verify(audit).recordRequest(AuditEntityType.CURRENCY, 1L, "KES", actor);
    }

    @Test
    void currencyRestBodiesShareEveryCurrencyFieldAcrossTargets() throws Exception {
        ObjectMapper json = new ObjectMapper();
        Map<String, JsonNode> bodies = new ConcurrentHashMap<>();
        Map<String, String> paths = new ConcurrentHashMap<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/identity/reference/currencies/", exchange -> {
            String target = exchange.getRequestHeaders().getFirst("X-Identity-Service-Token");
            bodies.put(target, json.readTree(exchange.getRequestBody()));
            paths.put(target, exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        try {
            ReferenceSyncProperties targets = new ReferenceSyncProperties();
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            configure(targets.getCollection(), baseUrl, "collection-test-token");
            configure(targets.getPayout(), baseUrl, "payout-test-token");
            configure(targets.getFinance(), baseUrl, "finance-test-token");
            when(jdbc.query(anyString(), ArgumentMatchers.<RowMapper<ReferenceCurrencyCopy>>any(), eq("KES")))
                    .thenReturn(List.of(new ReferenceCurrencyCopy((short) 1, "KES", "404", "Kenyan shilling", 2)));

            ReferenceDeliveryResult result = new ReferenceDeliveryService(jdbc, targets, audit)
                    .deliverCurrency("KES", actor);

            assertThat(result.currency()).containsEntry("collection", "DELIVERED")
                    .containsEntry("payout", "DELIVERED").containsEntry("finance", "DELIVERED");
            for (String target : List.of("collection-test-token", "payout-test-token")) {
                assertThat(paths.get(target)).isEqualTo("PUT /internal/identity/reference/currencies/1");
            }
            assertThat(paths.get("finance-test-token")).isEqualTo("PUT /internal/identity/reference/currencies/KES");
            JsonNode sharedBody = bodies.get("finance-test-token");
            assertThat(sharedBody.get("minorUnits").asInt()).isEqualTo(2);
            assertThat(sharedBody.get("currencyCode").asText()).isEqualTo("KES");
            assertThat(bodies.get("collection-test-token")).isEqualTo(sharedBody);
            assertThat(bodies.get("payout-test-token")).isEqualTo(sharedBody);
        } finally {
            server.stop(0);
        }
    }

    private static void configure(ReferenceSyncProperties.Target target, String baseUrl, String token) {
        target.setBaseUrl(baseUrl);
        target.setToken(token);
    }

    private ReferenceDeliveryService service() {
        return new ReferenceDeliveryService(jdbc, new ReferenceSyncProperties(), audit);
    }
}
