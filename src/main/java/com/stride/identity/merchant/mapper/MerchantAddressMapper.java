package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.platform.organisation.OrganisationAddress;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.shared.util.TextNormaliser;
import org.springframework.stereotype.Component;

/** Converts merchant addresses: request input into a new or existing {@code organisation_address} row, and a row into the profile DTO. */
@Component
public class MerchantAddressMapper {

    public OrganisationAddress toNewAddress(long merchantId, MerchantCaptureRequest.Address input, Country country) {
        OrganisationAddress address = new OrganisationAddress();
        address.setOrganisationId(merchantId);
        address.setAddressType(input.getAddressType());
        updateAddress(address, input, country);
        return address;
    }

    /** Replaces every detail of the address except its merchant and type. */
    public void updateAddress(OrganisationAddress address, MerchantCaptureRequest.Address input, Country country) {
        address.setAddressLine1(input.getAddressLine1().trim());
        address.setAddressLine2(TextNormaliser.trimOrNull(input.getAddressLine2()));
        address.setCity(input.getCity().trim());
        address.setRegion(TextNormaliser.trimOrNull(input.getRegion()));
        address.setPostalCode(TextNormaliser.trimOrNull(input.getPostalCode()));
        address.setCountry(country);
    }

    public MerchantProfileResponse.Address toAddressResponse(OrganisationAddress address) {
        return MerchantProfileResponse.Address.builder()
                .addressType(address.getAddressType())
                .addressLine1(address.getAddressLine1())
                .addressLine2(address.getAddressLine2())
                .city(address.getCity())
                .region(address.getRegion())
                .postalCode(address.getPostalCode())
                .countryCode(address.getCountry().getCountryCode())
                .build();
    }
}
