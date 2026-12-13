package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.platform.organisation.OrganisationAddress;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.shared.util.TextValues;
import org.springframework.stereotype.Component;

/** Converts merchant addresses: request input into a new {@code organisation_address} row, and a row into the profile DTO. */
@Component
public class MerchantAddressMapper {

    public OrganisationAddress toNewAddress(final long merchantId, final MerchantCaptureRequest.Address input, final Country country) {
        OrganisationAddress address = new OrganisationAddress();
        address.setOrganisationId(merchantId);
        address.setAddressType(input.getAddressType());
        address.setAddressLine1(input.getAddressLine1().trim());
        address.setAddressLine2(TextValues.trimOrNull(input.getAddressLine2()));
        address.setCity(input.getCity().trim());
        address.setRegion(TextValues.trimOrNull(input.getRegion()));
        address.setPostalCode(TextValues.trimOrNull(input.getPostalCode()));
        address.setCountry(country);
        return address;
    }

    public MerchantProfileResponse.Address toAddressResponse(final OrganisationAddress address) {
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
