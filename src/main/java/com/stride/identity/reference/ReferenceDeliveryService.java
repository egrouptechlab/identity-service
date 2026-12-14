package com.stride.identity.reference;

import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.shared.exception.NotFoundException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Copies Identity-owned currency and country rows to Collection, Payout, and Finance over their
 * internal REST contracts. A country is sent to a peer only after its currency is delivered;
 * each target's outcome is returned independently, and audit commits before network calls begin.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReferenceDeliveryService {
    private static final String TOKEN_HEADER = "X-Identity-Service-Token";
    private final JdbcTemplate jdbc;
    private final ReferenceSyncProperties targets;
    private final ReferenceDeliveryAudit audit;
    /** One client for every delivery: short timeouts, since an operator waits on the response. */
    private final RestClient http = RestClient.builder().requestFactory(timeouts()).build();

    public ReferenceDeliveryResult deliverCurrency(String code, AccessSession actor) {
        ReferenceCurrencyCopy source = requireCurrency(code);
        audit.recordRequest(AuditEntityType.CURRENCY, source.id(), code, actor);
        Map<String, String> outcomes = pushCurrency(source);
        log.info("[Reference][Deliver] currency delivery finished: code={}, outcomes={}", code, outcomes);
        return new ReferenceDeliveryResult("CURRENCY", code, outcomes, Map.of());
    }

    public ReferenceDeliveryResult deliverCountry(String code, AccessSession actor) {
        ReferenceCountryCopy source = requireCountry(code);
        ReferenceCurrencyCopy currency = requireCurrency(source.currencyCode());
        audit.recordRequest(AuditEntityType.COUNTRY, source.id(), code, actor);
        Map<String, String> currencyResults = pushCurrency(currency);
        Map<String, String> countryResults = new LinkedHashMap<>();
        countryResults.put("collection", "DELIVERED".equals(currencyResults.get("collection"))
                ? deliver(targets.getCollection(), "/internal/identity/reference/countries/" + source.id(), source)
                : "CURRENCY_NOT_DELIVERED");
        countryResults.put("payout", "DELIVERED".equals(currencyResults.get("payout"))
                ? deliver(targets.getPayout(), "/internal/identity/reference/countries/" + source.id(), source)
                : "CURRENCY_NOT_DELIVERED");
        Map<String, String> countryOutcomes = Map.copyOf(countryResults);
        log.info("[Reference][Deliver] country delivery finished: code={}, currency={}, country={}",
                code, currencyResults, countryOutcomes);
        return new ReferenceDeliveryResult("COUNTRY", code, currencyResults, countryOutcomes);
    }

    private Map<String, String> pushCurrency(ReferenceCurrencyCopy source) {
        Map<String, String> results = new LinkedHashMap<>();
        String path = "/internal/identity/reference/currencies/" + source.id();
        results.put("collection", deliver(targets.getCollection(), path, source));
        results.put("payout", deliver(targets.getPayout(), path, source));
        results.put("finance", deliver(targets.getFinance(),
                "/internal/identity/reference/currencies/" + source.currencyCode(), source));
        return Map.copyOf(results);
    }

    private ReferenceCurrencyCopy requireCurrency(String code) {
        List<ReferenceCurrencyCopy> found = jdbc.query("""
                SELECT id, currency_code, numeric_code, name, minor_units
                FROM dbo.currency WHERE currency_code = ?
                """, (rs, row) -> new ReferenceCurrencyCopy(checkedShort(rs.getLong("id")),
                rs.getString("currency_code").trim(), rs.getString("numeric_code").trim(),
                rs.getString("name"), rs.getInt("minor_units")), code);
        if (found.isEmpty()) throw new NotFoundException("Currency not found.");
        return found.getFirst();
    }

    private ReferenceCountryCopy requireCountry(String code) {
        List<ReferenceCountryCopy> found = jdbc.query("""
                SELECT c.id, c.country_code, c.alpha3_code, c.numeric_code, c.name,
                       cur.currency_code, c.dial_code, c.national_number_length
                FROM dbo.country c JOIN dbo.currency cur ON cur.id = c.currency_id
                WHERE c.country_code = ? AND c.is_deleted = 0
                """, (rs, row) -> new ReferenceCountryCopy(checkedShort(rs.getLong("id")),
                rs.getString("country_code").trim(), rs.getString("alpha3_code").trim(),
                rs.getString("numeric_code").trim(), rs.getString("name"),
                rs.getString("currency_code").trim(), rs.getString("dial_code").trim(),
                checkedByte(rs.getInt("national_number_length"))), code);
        if (found.isEmpty()) throw new NotFoundException("Country not found.");
        return found.getFirst();
    }

    private static Short checkedShort(long id) {
        if (id <= 0 || id > Short.MAX_VALUE) throw new IllegalStateException("reference ID exceeds peer range");
        return (short) id;
    }

    private static Byte checkedByte(int value) {
        if (value <= 0 || value > Byte.MAX_VALUE) throw new IllegalStateException("national number length is invalid");
        return (byte) value;
    }

    private String deliver(ReferenceSyncProperties.Target target, String path, Object body) {
        if (target.getBaseUrl() == null || target.getBaseUrl().isBlank()
                || target.getToken() == null || target.getToken().isBlank()) return "NOT_CONFIGURED";
        try {
            http.put()
                    .uri(URI.create(target.getBaseUrl().replaceAll("/+$", "") + path))
                    .header(TOKEN_HEADER, target.getToken()).body(body).retrieve().toBodilessEntity();
            return "DELIVERED";
        } catch (RestClientResponseException response) {
            log.warn("[Reference][Deliver] peer refused: path={}, status={}", path, response.getStatusCode().value());
            return "HTTP_" + response.getStatusCode().value();
        } catch (RestClientException failure) {
            log.warn("[Reference][Deliver] peer unreachable: path={}, cause={}", path,
                    failure.getMostSpecificCause().getClass().getSimpleName());
            return "UNREACHABLE";
        }
    }

    private static SimpleClientHttpRequestFactory timeouts() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(2000);
        requestFactory.setReadTimeout(5000);
        return requestFactory;
    }
}
