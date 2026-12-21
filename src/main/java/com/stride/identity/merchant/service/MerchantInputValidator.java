package com.stride.identity.merchant.service;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.model.MerchantReferenceCodes;
import com.stride.identity.platform.person.PersonIdTypes;
import com.stride.identity.shared.exception.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.experimental.UtilityClass;

/**
 * Checks merchant capture input against the reference lists in {@link MerchantReferenceCodes}.
 * Bean validation on the DTOs already covers required fields, lengths and formats.
 */
@UtilityClass
class MerchantInputValidator {

    static void requireOrganisationType(String field, String organisationType) {
        if (!MerchantReferenceCodes.ORGANISATION_TYPES.contains(organisationType)) {
            throw ValidationException.field(field, "Choose a supported organisation type.");
        }
    }

    static void requireAddressType(String field, String addressType) {
        if (!MerchantReferenceCodes.ADDRESS_TYPES.contains(addressType)) {
            throw ValidationException.field(field, "Choose a supported address type.");
        }
    }

    /** Each address type is allowed at most once per merchant. */
    static void requireDistinctAddressTypes(List<MerchantCaptureRequest.Address> addresses) {
        Set<String> seen = new HashSet<>();
        for (MerchantCaptureRequest.Address address : addresses) {
            if (!MerchantReferenceCodes.ADDRESS_TYPES.contains(address.getAddressType()) || !seen.add(address.getAddressType())) {
                throw ValidationException.field("addresses", "Use each supported address type at most once.");
            }
        }
    }

    /** @param fieldPrefix {@code ""} for a single person, {@code "people.<index>."} inside a capture request */
    static void requirePersonCodes(String fieldPrefix, MerchantCaptureRequest.Person person) {
        if (!MerchantReferenceCodes.RELATIONSHIPS.contains(person.getRelationship())) {
            throw ValidationException.field(fieldPrefix + "relationship", "Choose a supported relationship.");
        }
        if (person.getIdType() != null && !PersonIdTypes.ALL.contains(person.getIdType())) {
            throw ValidationException.field(fieldPrefix + "idType", "Choose a supported ID type.");
        }
    }
}
