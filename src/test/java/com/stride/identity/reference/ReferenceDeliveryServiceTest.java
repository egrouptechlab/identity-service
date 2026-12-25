package com.stride.identity.reference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.paymentservice.PaymentServiceClient;
import com.stride.identity.platform.paymentservice.PaymentServiceSettings;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.reference.Currency;
import com.stride.identity.platform.reference.CurrencyRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.NotFoundException;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ReferenceDeliveryServiceTest {
    @Mock
    CountryRepository countryRepository;
    @Mock
    CurrencyRepository currencyRepository;
    @Mock
    AuditWriter audit;
    private final AccessSession actor = new AccessSession(PrincipalType.USER, 7L, "family");
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, JsonNode> bodies = new ConcurrentHashMap<>();
    private final Map<String, String> paths = new ConcurrentHashMap<>();
    private final PaymentServiceSettings paymentServices = new PaymentServiceSettings();
    private HttpServer server;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/identity/reference/", exchange -> {
            String token = exchange.getRequestHeaders().getFirst("X-Identity-Service-Token");
            String path = exchange.getRequestURI().getPath();
            String kind = path.contains("/countries/") ? "country:" : "currency:";
            bodies.put(kind + token, json.readTree(exchange.getRequestBody()));
            paths.put(kind + token, exchange.getRequestMethod() + " " + path);
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void missingCurrencyUsesTheNotFoundContract() {
        when(currencyRepository.findByCurrencyCode("KES")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().deliverCurrency("KES", actor)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void unconfiguredServicesAreReportedAndTheActingUserAudited() {
        when(currencyRepository.findByCurrencyCode("KES")).thenReturn(Optional.of(shilling()));

        ReferenceDeliveryResult result = service().deliverCurrency("KES", actor);

        assertThat(result.getCurrency()).containsEntry("collection", "NOT_CONFIGURED")
                .containsEntry("payout", "NOT_CONFIGURED").containsEntry("finance", "NOT_CONFIGURED");
        verify(audit).record(argThat(entry -> entry.getAction() == AuditAction.REFERENCE_DELIVERY_REQUESTED
                && AuditEntityType.CURRENCY.equals(entry.getEntityType()) && entry.getEntityId() == 1L));
    }

    @Test
    void everyServiceReceivesTheSameCurrencyBody() {
        configureAll();
        when(currencyRepository.findByCurrencyCode("KES")).thenReturn(Optional.of(shilling()));

        ReferenceDeliveryResult result = service().deliverCurrency("KES", actor);

        assertThat(result.getCurrency()).containsEntry("collection", "DELIVERED")
                .containsEntry("payout", "DELIVERED").containsEntry("finance", "DELIVERED");
        for (String token : List.of("collection-test-token", "payout-test-token")) {
            assertThat(paths.get("currency:" + token)).isEqualTo("PUT /internal/identity/reference/currencies/1");
        }
        assertThat(paths.get("currency:finance-test-token")).isEqualTo("PUT /internal/identity/reference/currencies/KES");
        JsonNode body = bodies.get("currency:finance-test-token");
        assertThat(body.get("minorUnits").asInt()).isEqualTo(2);
        assertThat(body.get("currencyCode").asText()).isEqualTo("KES");
        assertThat(bodies.get("currency:collection-test-token")).isEqualTo(body);
        assertThat(bodies.get("currency:payout-test-token")).isEqualTo(body);
    }

    @Test
    void countryIsSentWithItsCurrencyToCollectionAndPayout() {
        configureAll();
        when(countryRepository.findWithCurrencyByCountryCodeAndDeletedFalse("KE")).thenReturn(Optional.of(kenya()));

        ReferenceDeliveryResult result = service().deliverCountry("KE", actor);

        assertThat(result.getCountry()).containsEntry("collection", "DELIVERED").containsEntry("payout", "DELIVERED");
        assertThat(paths.get("country:collection-test-token")).isEqualTo("PUT /internal/identity/reference/countries/3");
        JsonNode body = bodies.get("country:payout-test-token");
        assertThat(body.get("alpha3Code").asText()).isEqualTo("KEN");
        assertThat(body.get("currencyCode").asText()).isEqualTo("KES");
        assertThat(body.get("nationalNumberLength").asInt()).isEqualTo(9);
        verify(audit).record(argThat(entry -> entry.getAction() == AuditAction.REFERENCE_DELIVERY_REQUESTED
                && AuditEntityType.COUNTRY.equals(entry.getEntityType()) && entry.getEntityId() == 3L));
    }

    private void configureAll() {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        configure(paymentServices.getCollection(), baseUrl, "collection-test-token");
        configure(paymentServices.getPayout(), baseUrl, "payout-test-token");
        configure(paymentServices.getFinance(), baseUrl, "finance-test-token");
    }

    private static void configure(PaymentServiceSettings.Endpoint endpoint, String baseUrl, String token) {
        endpoint.setBaseUrl(baseUrl);
        endpoint.setToken(token);
    }

    private ReferenceDeliveryService service() {
        return new ReferenceDeliveryService(countryRepository, currencyRepository, paymentServices, new PaymentServiceClient(), audit);
    }

    private static Currency shilling() {
        Currency currency = new Currency();
        ReflectionTestUtils.setField(currency, "id", 1L);
        ReflectionTestUtils.setField(currency, "currencyCode", "KES");
        ReflectionTestUtils.setField(currency, "numericCode", "404");
        ReflectionTestUtils.setField(currency, "name", "Kenyan shilling");
        ReflectionTestUtils.setField(currency, "minorUnits", 2);
        return currency;
    }

    private static Country kenya() {
        Country country = new Country();
        ReflectionTestUtils.setField(country, "id", 3L);
        ReflectionTestUtils.setField(country, "countryCode", "KE");
        ReflectionTestUtils.setField(country, "alpha3Code", "KEN");
        ReflectionTestUtils.setField(country, "numericCode", "404");
        ReflectionTestUtils.setField(country, "name", "Kenya");
        ReflectionTestUtils.setField(country, "currency", shilling());
        ReflectionTestUtils.setField(country, "dialCode", "254");
        ReflectionTestUtils.setField(country, "nationalNumberLength", 9);
        return country;
    }
}
