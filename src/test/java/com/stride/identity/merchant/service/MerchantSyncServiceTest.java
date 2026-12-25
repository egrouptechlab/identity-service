package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.merchant.dto.MerchantSyncRequest;
import com.stride.identity.merchant.dto.MerchantSyncResult;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.paymentservice.PaymentServiceClient;
import com.stride.identity.platform.paymentservice.PaymentServiceSettings;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.Currency;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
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
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class MerchantSyncServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final PaymentServiceSettings paymentServices = new PaymentServiceSettings();
    private final MerchantLookup merchantLookup = mock(MerchantLookup.class);
    private final AuditWriter auditWriter = mock(AuditWriter.class);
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
        service = new MerchantSyncService(new MerchantMapper(), merchantLookup, paymentServices, new PaymentServiceClient(), events, auditWriter);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void sendsTheMerchantToEachConfiguredService() {
        configure(paymentServices.getCollection(), "collection-test-token");
        configure(paymentServices.getFinance(), "finance-test-token");

        service.sendAfterCommit(merchant());
        assertThat(requests).isEmpty();
        sendAnnouncedRequest();

        assertThat(requests).containsExactlyInAnyOrder("PUT /internal/identity/merchants/12 collection-test-token", "PUT /internal/identity/merchants/12 finance-test-token");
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
    void sendsOnlyAfterTheChangeCommits() throws Exception {
        TransactionalEventListener listener = MerchantSyncService.class.getMethod("send", MerchantSyncRequest.class)
                .getAnnotation(TransactionalEventListener.class);
        assertThat(listener.phase()).isEqualTo(TransactionPhase.AFTER_COMMIT);
        assertThat(listener.fallbackExecution()).isFalse();
    }

    @Test
    void refusalIsLoggedWithTheServiceAndNeverThrown(CapturedOutput output) {
        configure(paymentServices.getCollection(), "collection-test-token");
        configure(paymentServices.getPayout(), "payout-test-token");

        service.sendAfterCommit(merchant());
        sendAnnouncedRequest();

        assertThat(output).contains("[MerchantSync][Send] merchant not sent to every service")
                .contains("payout=HTTP_422").contains("collection=DELIVERED").contains("finance=NOT_CONFIGURED")
                .doesNotContain("ops@acme.example");
    }

    @Test
    void resyncLooksUpTheMerchantAndSendsItToEachConfiguredService() {
        configure(paymentServices.getCollection(), "collection-test-token");
        configure(paymentServices.getPayout(), "payout-test-token");
        when(merchantLookup.requireWithCountry(12L)).thenReturn(merchant());
        AccessSession actor = new AccessSession(PrincipalType.USER, 7L, "family");

        MerchantSyncResult result = service.resync(12L, actor);

        assertThat(result.getOrganisationId()).isEqualTo(12L);
        assertThat(result.getResults()).containsEntry("collection", "DELIVERED")
                .containsEntry("payout", "HTTP_422").containsEntry("finance", "NOT_CONFIGURED");
        verify(auditWriter).record(argThat(entry -> entry.getAction() == AuditAction.MERCHANT_SYNC_REQUESTED
                && AuditEntityType.ORGANISATION.equals(entry.getEntityType()) && entry.getEntityId() == 12L
                && entry.getOrganisationId() == 12L));
    }

    @Test
    void resyncRefusesAMerchantNotYetApproved() {
        Organisation pending = merchant();
        pending.setStatus(OrganisationStatus.PENDING);
        when(merchantLookup.requireWithCountry(12L)).thenReturn(pending);
        AccessSession actor = new AccessSession(PrincipalType.USER, 7L, "family");

        assertThatThrownBy(() -> service.resync(12L, actor))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MERCHANT_NOT_ACTIVE));
        verifyNoInteractions(auditWriter);
    }

    @Test
    void resyncThrowsWhenTheMerchantIsNotFound() {
        when(merchantLookup.requireWithCountry(99L)).thenThrow(new NotFoundException(MerchantLookup.MERCHANT_NOT_FOUND));
        AccessSession actor = new AccessSession(PrincipalType.USER, 7L, "family");

        assertThatThrownBy(() -> service.resync(99L, actor)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(auditWriter);
    }

    private void configure(PaymentServiceSettings.Endpoint endpoint, String token) {
        endpoint.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        endpoint.setToken(token);
    }

    /** Stands in for Spring delivering the event after commit: sends what {@code sendAfterCommit} announced. */
    private void sendAnnouncedRequest() {
        ArgumentCaptor<MerchantSyncRequest> announced = ArgumentCaptor.forClass(MerchantSyncRequest.class);
        verify(events).publishEvent(announced.capture());
        service.send(announced.getValue());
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
        merchant.setStatus(OrganisationStatus.ACTIVE);
        return merchant;
    }
}
