package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.model.MerchantReferenceCodes;
import com.stride.onboarding.shared.exception.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks merchant capture input against the reference lists in {@link MerchantReferenceCodes}.
 * Bean validation on the DTOs already covers required fields, lengths and formats.
 */
final class MerchantInputValidator {

    private MerchantInputValidator() {
    }

    static void requireOrganisationType(final String field, final String organisationType) {
        if (!MerchantReferenceCodes.ORGANISATION_TYPES.contains(organisationType)) {
            throw ValidationException.field(field, "Choose a supported organisation type.");
        }
    }

    static void requireAddressType(final String field, final String addressType) {
        if (!MerchantReferenceCodes.ADDRESS_TYPES.contains(addressType)) {
            throw ValidationException.field(field, "Choose a supported address type.");
        }
    }

    /** Each address type is allowed at most once per merchant. */
    static void requireDistinctAddressTypes(final List<MerchantCaptureRequest.Address> addresses) {
        Set<String> seen = new HashSet<>();
        for (MerchantCaptureRequest.Address address : addresses) {
            if (!MerchantReferenceCodes.ADDRESS_TYPES.contains(address.addressType()) || !seen.add(address.addressType())) {
                throw ValidationException.field("addresses", "Use each supported address type at most once.");
            }
        }
    }

    /** @param fieldPrefix {@code ""} for a single person, {@code "people."} inside a capture request */
    static void requirePersonCodes(final String fieldPrefix, final MerchantCaptureRequest.Person person) {
        if (!MerchantReferenceCodes.RELATIONSHIPS.contains(person.relationship())) {
            throw ValidationException.field(fieldPrefix + "relationship", "Choose a supported relationship.");
        }
        if (person.idType() != null && !MerchantReferenceCodes.ID_TYPES.contains(person.idType())) {
            throw ValidationException.field(fieldPrefix + "id_type", "Choose a supported ID type.");
        }
    }
}
