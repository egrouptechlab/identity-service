package com.stride.onboarding.merchant.mapper;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.dto.MerchantFeatureDto;
import com.stride.onboarding.merchant.dto.MerchantRowDto;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.model.OrganisationProduct;
import com.stride.onboarding.shared.model.Country;
import com.stride.onboarding.shared.model.Product;
import com.stride.onboarding.shared.model.StatusCodes;
import com.stride.onboarding.shared.util.TextValues;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Converts merchant records: a capture request into a new {@code organisation} row and its KYB
 * row, and a merchant into the list/board row and its feature entries. Pure conversion: no
 * repository calls, no business rules.
 */
@Component
public class MerchantMapper {

    /** A new merchant, {@code PENDING} until KYB is approved. */
    public Organisation toNewMerchant(final MerchantCaptureRequest request, final Country country, final Instant now) {
        Organisation merchant = new Organisation();
        merchant.setLegalName(request.legalName().trim());
        merchant.setTradingName(request.tradingName().trim());
        merchant.setOrganisationType(request.organisationType());
        merchant.setRegistrationNumber(request.registrationNumber().trim());
        merchant.setTaxNumber(TextValues.trimOrNull(request.taxNumber()));
        merchant.setEmail(TextValues.lowerCaseOrNull(request.email()));
        merchant.setPhoneNumber(TextValues.trimOrNull(request.phoneNumber()));
        merchant.setWebsite(TextValues.trimOrNull(request.website()));
        merchant.setCountry(country);
        merchant.setStatus(StatusCodes.PENDING);
        merchant.setCreatedAt(now);
        merchant.setUpdatedAt(now);
        return merchant;
    }

    /** The merchant's KYB record: its {@code psp}/{@code MERCHANT} product row, starting {@code PENDING}. */
    public OrganisationProduct toNewKybRecord(final long merchantId, final Product pspProduct, final Instant now) {
        OrganisationProduct kyb = new OrganisationProduct();
        kyb.setOrganisationId(merchantId);
        kyb.setProduct(pspProduct);
        kyb.setProductRole(MerchantCodes.MERCHANT_ROLE);
        kyb.setStatus(StatusCodes.PENDING);
        kyb.setCreatedAt(now);
        kyb.setUpdatedAt(now);
        return kyb;
    }

    /**
     * @param kybStatus       the merchant's KYB status
     * @param stage           the derived onboarding stage
     * @param effectiveStatus the derived effective status
     */
    public MerchantRowDto toMerchantRowDto(final Organisation merchant, final String kybStatus, final String stage,
                                           final String effectiveStatus, final List<MerchantFeatureDto> features,
                                           final long documentCount) {
        return MerchantRowDto.builder()
                .id(merchant.getId())
                .legalName(merchant.getLegalName())
                .tradingName(merchant.getTradingName())
                .registrationNumber(merchant.getRegistrationNumber())
                .countryCode(merchant.getCountry().getCountryCode())
                .merchantCode(null)
                .status(merchant.getStatus())
                .kybStatus(kybStatus)
                .stage(stage)
                .effectiveStatus(effectiveStatus)
                .features(features)
                .documentCount(documentCount)
                .createdAt(merchant.getCreatedAt())
                .updatedAt(merchant.getUpdatedAt())
                .build();
    }

    /** A feature as the list shows it: code and status only. */
    public MerchantFeatureDto toFeatureSummaryDto(final OrganisationProduct feature) {
        return new MerchantFeatureDto(feature.getProduct().getCode(), feature.getStatus());
    }

    /** A feature as the profile shows it, with its status description. */
    public MerchantFeatureDto toFeatureDetailDto(final OrganisationProduct feature) {
        return new MerchantFeatureDto(feature.getProduct().getCode(), feature.getStatus(), feature.getStatusDescription(), false);
    }
}
