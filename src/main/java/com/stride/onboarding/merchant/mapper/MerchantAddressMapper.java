package com.stride.onboarding.merchant.mapper;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.model.OrganisationAddress;
import com.stride.onboarding.shared.model.Country;
import com.stride.onboarding.shared.util.TextValues;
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

    public MerchantProfileDto.Address toAddressDto(final OrganisationAddress address) {
        return new MerchantProfileDto.Address(address.getAddressType(), address.getAddressLine1(), address.getAddressLine2(),
                address.getCity(), address.getRegion(), address.getPostalCode(), address.getCountry().getCountryCode());
    }
}
