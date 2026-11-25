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
        address.setAddressType(input.addressType());
        address.setAddressLine1(input.addressLine1().trim());
        address.setAddressLine2(TextValues.trimOrNull(input.addressLine2()));
        address.setCity(input.city().trim());
        address.setRegion(TextValues.trimOrNull(input.region()));
        address.setPostalCode(TextValues.trimOrNull(input.postalCode()));
        address.setCountry(country);
        return address;
    }

    public MerchantProfileResponse.Address toAddressResponse(final OrganisationAddress address) {
        return new MerchantProfileResponse.Address(address.getAddressType(), address.getAddressLine1(), address.getAddressLine2(),
                address.getCity(), address.getRegion(), address.getPostalCode(), address.getCountry().getCountryCode());
    }
}
