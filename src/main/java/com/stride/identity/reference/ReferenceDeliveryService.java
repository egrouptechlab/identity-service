package com.stride.identity.reference;

import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.paymentservice.PaymentServiceClient;
import com.stride.identity.platform.paymentservice.PaymentServiceSettings;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.reference.Currency;
import com.stride.identity.platform.reference.CurrencyRepository;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.shared.exception.NotFoundException;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Copies Identity-owned currency and country rows to Collection, Payout, and Finance over their
 * internal REST contracts. A country is sent to a service only after its currency is delivered;
 * each service's outcome is returned independently, and audit commits before network calls begin.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ReferenceDeliveryService {
    private static final String CURRENCIES_PATH = "/internal/identity/reference/currencies/";
    private static final String COUNTRIES_PATH = "/internal/identity/reference/countries/";

    private final CountryRepository countryRepository;
    private final CurrencyRepository currencyRepository;
    private final PaymentServiceSettings paymentServices;
    private final PaymentServiceClient paymentServiceClient;
    private final AuditWriter audit;

    public ReferenceDeliveryResult deliverCurrency(String code, AccessSession actor) {
        Currency currency = currencyRepository.findByCurrencyCode(code)
                .orElseThrow(() -> new NotFoundException("Currency not found."));
        ReferenceCurrencyCopy copy = toCopy(currency);
        recordRequest(AuditEntityType.CURRENCY, copy.getId(), code, actor);
        Map<String, String> outcomes = sendCurrency(copy);
        log.info("[Reference][Deliver] currency delivery finished: code={}, outcomes={}", code, outcomes);
        return new ReferenceDeliveryResult("CURRENCY", code, outcomes, Map.of());
    }

    public ReferenceDeliveryResult deliverCountry(String code, AccessSession actor) {
        Country country = countryRepository.findWithCurrencyByCountryCodeAndDeletedFalse(code)
                .orElseThrow(() -> new NotFoundException("Country not found."));
        ReferenceCountryCopy copy = toCopy(country);
        recordRequest(AuditEntityType.COUNTRY, copy.getId(), code, actor);
        Map<String, String> currencyResults = sendCurrency(toCopy(country.getCurrency()));
        Map<String, String> countryResults = new LinkedHashMap<>();
        countryResults.put("collection", PaymentServiceClient.DELIVERED.equals(currencyResults.get("collection"))
                ? paymentServiceClient.put(paymentServices.getCollection(), COUNTRIES_PATH + copy.getId(), copy)
                : "CURRENCY_NOT_DELIVERED");
        countryResults.put("payout", PaymentServiceClient.DELIVERED.equals(currencyResults.get("payout"))
                ? paymentServiceClient.put(paymentServices.getPayout(), COUNTRIES_PATH + copy.getId(), copy)
                : "CURRENCY_NOT_DELIVERED");
        Map<String, String> countryOutcomes = Map.copyOf(countryResults);
        log.info("[Reference][Deliver] country delivery finished: code={}, currency={}, country={}",
                code, currencyResults, countryOutcomes);
        return new ReferenceDeliveryResult("COUNTRY", code, currencyResults, countryOutcomes);
    }

    private Map<String, String> sendCurrency(ReferenceCurrencyCopy copy) {
        Map<String, String> results = new LinkedHashMap<>();
        results.put("collection", paymentServiceClient.put(paymentServices.getCollection(), CURRENCIES_PATH + copy.getId(), copy));
        results.put("payout", paymentServiceClient.put(paymentServices.getPayout(), CURRENCIES_PATH + copy.getId(), copy));
        results.put("finance", paymentServiceClient.put(paymentServices.getFinance(), CURRENCIES_PATH + copy.getCurrencyCode(), copy));
        return Map.copyOf(results);
    }

    private static ReferenceCurrencyCopy toCopy(Currency currency) {
        return ReferenceCurrencyCopy.builder()
                .id(checkedShort(currency.getId()))
                .currencyCode(currency.getCurrencyCode().trim())
                .numericCode(currency.getNumericCode().trim())
                .name(currency.getName())
                .minorUnits(currency.getMinorUnits())
                .build();
    }

    private static ReferenceCountryCopy toCopy(Country country) {
        return ReferenceCountryCopy.builder()
                .id(checkedShort(country.getId()))
                .countryCode(country.getCountryCode().trim())
                .alpha3Code(country.getAlpha3Code().trim())
                .numericCode(country.getNumericCode().trim())
                .name(country.getName())
                .currencyCode(country.getCurrency().getCurrencyCode().trim())
                .dialCode(country.getDialCode().trim())
                .nationalNumberLength(checkedByte(country.getNationalNumberLength()))
                .build();
    }

    /** The payment services keep these IDs as {@code smallint}. */
    private static Short checkedShort(long id) {
        if (id <= 0 || id > Short.MAX_VALUE) throw new IllegalStateException("reference ID exceeds the payment services' range");
        return (short) id;
    }

    private static Byte checkedByte(int value) {
        if (value <= 0 || value > Byte.MAX_VALUE) throw new IllegalStateException("national number length is invalid");
        return (byte) value;
    }

    /** Commits the actor, reference entity and code before any peer call starts. */
    private void recordRequest(String entityType, long entityId, String code, AccessSession actor) {
        audit.record(AuditEntry.performedBy(actor)
                .action(AuditAction.REFERENCE_DELIVERY_REQUESTED)
                .entityType(entityType)
                .entityId(entityId)
                .newValues(Map.of("code", code))
                .build());
    }
}
