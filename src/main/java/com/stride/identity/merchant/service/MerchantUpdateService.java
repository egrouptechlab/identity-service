package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.shared.dto.FieldErrorDto;
import com.stride.identity.merchant.exception.DuplicateMerchantException;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.shared.util.DbTime;
import com.stride.identity.shared.util.TextValues;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code PATCH /merchants/{id}} (ONB-03): changes only the fields the request sends. The body is
 * read as raw JSON so "sent as null" (clear it) can be told apart from "not sent" (leave it).
 * Any field not listed below is refused as {@code UNKNOWN_FIELD}.
 */
@Service
@RequiredArgsConstructor
public class MerchantUpdateService {

    static final String LEGAL_NAME = "legalName";
    static final String TRADING_NAME = "tradingName";
    static final String ORGANISATION_TYPE = "organisationType";
    static final String REGISTRATION_NUMBER = "registrationNumber";
    static final String TAX_NUMBER = "taxNumber";
    static final String EMAIL = "email";
    static final String PHONE_NUMBER = "phoneNumber";
    static final String WEBSITE = "website";
    static final String COUNTRY_CODE = "countryCode";
    /** The fields peer services keep; changing any of them sends the merchant to them again. */
    private static final List<String> SYNCED_FIELDS = List.of(TRADING_NAME, EMAIL, COUNTRY_CODE);

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_REGISTRATION_NUMBER_LENGTH = 40;
    private static final int MAX_TAX_NUMBER_LENGTH = 20;
    private static final int MAX_EMAIL_LENGTH = 254;
    private static final int MAX_WEBSITE_LENGTH = 255;
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern E164_DIGITS = Pattern.compile("[1-9][0-9]{1,14}");
    private static final String HTTPS_PREFIX = "https://";

    /** One editable field: how to read its current value (for the audit row) and how to set a new one. */
    private record EditableField(Function<Organisation, Object> currentValue, BiConsumer<Organisation, String> setter) {
    }

    /** Request field name -> how to edit it. A field not in this map can't be changed here. */
    private final Map<String, EditableField> editableFields = Map.of(
            LEGAL_NAME, new EditableField(Organisation::getLegalName, this::setLegalName),
            TRADING_NAME, new EditableField(Organisation::getTradingName, this::setTradingName),
            ORGANISATION_TYPE, new EditableField(Organisation::getOrganisationType, this::setOrganisationType),
            REGISTRATION_NUMBER, new EditableField(Organisation::getRegistrationNumber, this::setRegistrationNumber),
            TAX_NUMBER, new EditableField(Organisation::getTaxNumber, this::setTaxNumber),
            EMAIL, new EditableField(Organisation::getEmail, this::setEmail),
            PHONE_NUMBER, new EditableField(Organisation::getPhoneNumber, this::setPhoneNumber),
            WEBSITE, new EditableField(Organisation::getWebsite, this::setWebsite),
            COUNTRY_CODE, new EditableField(merchant -> merchant.getCountry().getCountryCode(), this::setCountry));

    private final MerchantLookup merchantLookup;
    private final OrganisationRepository organisationRepository;
    private final CountryRepository countryRepository;
    private final MerchantProfileService profileService;
    private final AuditWriter auditWriter;
    private final MerchantSyncService merchantSyncService;
    private final Clock clock;

    @Transactional
    public MerchantProfileResponse update(final long merchantId, final ObjectNode body, final AccessSession actor) {
        requireOnlyEditableFields(body);
        Organisation merchant = merchantLookup.require(merchantId);

        Map<String, Object> oldValues = new LinkedHashMap<>();
        Map<String, Object> newValues = new LinkedHashMap<>();
        for (Map.Entry<String, JsonNode> entry : body.properties()) {
            String fieldName = entry.getKey();
            String newValue = readText(fieldName, entry.getValue());
            EditableField field = editableFields.get(fieldName);
            oldValues.put(fieldName, field.currentValue().apply(merchant));
            field.setter().accept(merchant, newValue);
            newValues.put(fieldName, newValue);
        }

        requireUniqueRegistration(merchant);
        merchant.setUpdatedAt(DbTime.now(clock));
        organisationRepository.save(merchant);
        recordAudit(merchantId, oldValues, newValues, actor);
        if (SYNCED_FIELDS.stream().anyMatch(body::has)) {
            merchantSyncService.sendAfterCommit(merchant);
        }
        return profileService.get(merchantId);
    }

    private void requireOnlyEditableFields(final ObjectNode body) {
        for (Map.Entry<String, JsonNode> entry : body.properties()) {
            String fieldName = entry.getKey();
            if (!editableFields.containsKey(fieldName)) {
                throw new ValidationException(ErrorCode.UNKNOWN_FIELD, "This field is not accepted.",
                        List.of(new FieldErrorDto(fieldName, FieldErrorDto.UNKNOWN_FIELD, "This field is not accepted.")));
            }
        }
        if (body.isEmpty()) {
            throw new ValidationException("Change at least one field.", null);
        }
    }

    /** Every editable field is text; JSON {@code null} clears it. */
    private static String readText(final String fieldName, final JsonNode value) {
        if (value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw ValidationException.field(fieldName, "Use text or null.");
        }
        return value.asText().trim();
    }

    private void setLegalName(final Organisation merchant, final String value) {
        merchant.setLegalName(required(LEGAL_NAME, value, MAX_NAME_LENGTH));
    }

    private void setTradingName(final Organisation merchant, final String value) {
        merchant.setTradingName(required(TRADING_NAME, value, MAX_NAME_LENGTH));
    }

    private void setOrganisationType(final Organisation merchant, final String value) {
        MerchantInputValidator.requireOrganisationType(ORGANISATION_TYPE, value);
        merchant.setOrganisationType(value);
    }

    private void setRegistrationNumber(final Organisation merchant, final String value) {
        merchant.setRegistrationNumber(required(REGISTRATION_NUMBER, value, MAX_REGISTRATION_NUMBER_LENGTH));
    }

    private void setTaxNumber(final Organisation merchant, final String value) {
        merchant.setTaxNumber(optional(TAX_NUMBER, value, MAX_TAX_NUMBER_LENGTH));
    }

    private void setEmail(final Organisation merchant, final String value) {
        String email = optional(EMAIL, value, MAX_EMAIL_LENGTH);
        if (email != null && !EMAIL_PATTERN.matcher(email).matches()) {
            throw ValidationException.field(EMAIL, "Enter a valid email.");
        }
        merchant.setEmail(TextValues.lowerCaseOrNull(email));
    }

    private void setPhoneNumber(final Organisation merchant, final String value) {
        if (value != null && !E164_DIGITS.matcher(value).matches()) {
            throw ValidationException.field(PHONE_NUMBER, "Use E.164 digits.");
        }
        merchant.setPhoneNumber(value);
    }

    private void setWebsite(final Organisation merchant, final String value) {
        String website = optional(WEBSITE, value, MAX_WEBSITE_LENGTH);
        if (website != null && !website.startsWith(HTTPS_PREFIX)) {
            throw ValidationException.field(WEBSITE, "Use an HTTPS URL.");
        }
        merchant.setWebsite(website);
    }

    private void setCountry(final Organisation merchant, final String countryCode) {
        if (countryCode == null) {
            throw ValidationException.field(COUNTRY_CODE, "Choose a country.");
        }
        Country country = countryRepository.findByCountryCodeAndDeletedFalse(countryCode)
                .orElseThrow(() -> ValidationException.field(COUNTRY_CODE, "Choose a supported country."));
        merchant.setCountry(country);
    }

    /** A registration number belongs to one merchant per country. */
    private void requireUniqueRegistration(final Organisation merchant) {
        organisationRepository.findFirstByCountry_IdAndRegistrationNumberAndDeletedFalse(
                        merchant.getCountry().getId(), merchant.getRegistrationNumber())
                .filter(other -> !other.getId().equals(merchant.getId()))
                .ifPresent(other -> {
                    throw new DuplicateMerchantException(other.getId());
                });
    }

    private static String required(final String fieldName, final String value, final int maxLength) {
        if (value == null || value.isBlank() || value.length() > maxLength) {
            throw ValidationException.field(fieldName, "Enter a value up to " + maxLength + " characters.");
        }
        return value;
    }

    private static String optional(final String fieldName, final String value, final int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw ValidationException.field(fieldName, "Use at most " + maxLength + " characters.");
        }
        return value;
    }

    private void recordAudit(final long merchantId, final Map<String, Object> oldValues, final Map<String, Object> newValues,
                             final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(AuditAction.MERCHANT_UPDATED)
                .aboutMerchant(merchantId)
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }
}
