package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.paymentservice.PaymentServiceClient;
import com.stride.identity.platform.paymentservice.PaymentServiceSettings;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.Currency;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class MerchantSyncServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    private final PaymentServiceSettings paymentServices = new PaymentServiceSettings();
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final Map<String, JsonNode> bodies = new ConcurrentHashMap<>();
    private HttpServer server;
    private MerchantSyncService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/identity/merchants/", exchange -> {
            String token = exchange.getRequestHeaders().getFirst("X-Identity-Service-Token");
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath() + " " + token);
            bodies.put(token, json.readTree(exchange.getRequestBody()));
            exchange.sendResponseHeaders("payout-test-token".equals(token) ? 422 : 204, -1);
            exchange.close();
        });
        server.start();
        service = new MerchantSyncService(new MerchantMapper(), paymentServices, new PaymentServiceClient());
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void stop() {
        TransactionSynchronizationManager.clearSynchronization();
        server.stop(0);
    }

    @Test
    void sendsTheMerchantToEachServiceOnlyAfterCommit() {
        configure(paymentServices.getCollection(), "collection-test-token");
        configure(paymentServices.getFinance(), "finance-test-token");

        service.sendAfterCommit(merchant());
        assertThat(requests).isEmpty();
        commit();

        assertThat(requests).containsExactlyInAnyOrder(
                "PUT /internal/identity/merchants/12 collection-test-token",
                "PUT /internal/identity/merchants/12 finance-test-token");
        JsonNode body = bodies.get("collection-test-token");
        assertThat(body.get("organisationId").asLong()).isEqualTo(12);
        assertThat(body.get("tradingName").asText()).isEqualTo("Acme");
        assertThat(body.get("email").asText()).isEqualTo("ops@acme.example");
        assertThat(body.get("countryId").asLong()).isEqualTo(1);
        assertThat(body.get("countryCode").asText()).isEqualTo("KE");
        assertThat(body.get("currencyCode").asText()).isEqualTo("KES");
        assertThat(body.get("identityStatus").asText()).isEqualTo("ACTIVE");
        assertThat(bodies.get("finance-test-token")).isEqualTo(body);
    }

    @Test
    void refusalIsLoggedWithTheServiceAndNeverThrown(CapturedOutput output) {
        configure(paymentServices.getCollection(), "collection-test-token");
        configure(paymentServices.getPayout(), "payout-test-token");

        service.sendAfterCommit(merchant());
        commit();

        assertThat(output).contains("[MerchantSync][Send] merchant not sent to every service")
                .contains("payout=HTTP_422").contains("collection=DELIVERED").contains("finance=NOT_CONFIGURED")
                .doesNotContain("ops@acme.example");
    }

    @Test
    void rolledBackChangeSendsNothing() {
        configure(paymentServices.getCollection(), "collection-test-token");

        service.sendAfterCommit(merchant());
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(sync -> sync.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        assertThat(requests).isEmpty();
    }

    private void configure(PaymentServiceSettings.Endpoint endpoint, String token) {
        endpoint.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        endpoint.setToken(token);
    }

    private static void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    private static Organisation merchant() {
        Currency shilling = new Currency();
        ReflectionTestUtils.setField(shilling, "currencyCode", "KES");
        Country kenya = new Country();
        ReflectionTestUtils.setField(kenya, "id", 1L);
        ReflectionTestUtils.setField(kenya, "countryCode", "KE");
        ReflectionTestUtils.setField(kenya, "currency", shilling);
        Organisation merchant = new Organisation();
        merchant.setId(12L);
        merchant.setTradingName("Acme");
        merchant.setEmail("ops@acme.example");
        merchant.setCountry(kenya);
        merchant.setStatus("ACTIVE");
        return merchant;
    }
}
