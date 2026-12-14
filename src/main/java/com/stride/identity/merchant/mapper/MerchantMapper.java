package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.model.MerchantFeature;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantFeatureResponse;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.merchant.dto.MerchantSyncRequest;
import com.stride.identity.merchant.model.MerchantProgress;
import com.stride.identity.merchant.model.MerchantRowCounts;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.Product;
import com.stride.identity.platform.reference.StatusCodes;
import com.stride.identity.shared.util.TextValues;
import java.time.Instant;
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
        merchant.setLegalName(request.getLegalName().trim());
        merchant.setTradingName(request.getTradingName().trim());
        merchant.setOrganisationType(request.getOrganisationType());
        merchant.setRegistrationNumber(request.getRegistrationNumber().trim());
        merchant.setTaxNumber(TextValues.trimOrNull(request.getTaxNumber()));
        merchant.setEmail(TextValues.lowerCaseOrNull(request.getEmail()));
        merchant.setPhoneNumber(TextValues.trimOrNull(request.getPhoneNumber()));
        merchant.setWebsite(TextValues.trimOrNull(request.getWebsite()));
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
     * @param kyb             the merchant's KYB row, or {@code null}
     * @param stage           the derived onboarding stage
     * @param effectiveStatus the derived effective status
     */
    public MerchantRowResponse toMerchantRowResponse(final Organisation merchant, final MerchantProgress progress,
                                                     final MerchantRowCounts counts, final MerchantProfileResponse.Actor createdBy) {
        return MerchantRowResponse.builder()
                .id(merchant.getId())
                .legalName(merchant.getLegalName())
                .tradingName(merchant.getTradingName())
                .registrationNumber(merchant.getRegistrationNumber())
                .organisationType(merchant.getOrganisationType())
                .email(merchant.getEmail())
                .phoneNumber(merchant.getPhoneNumber())
                .countryCode(merchant.getCountry().getCountryCode())
                .countryName(merchant.getCountry().getName())
                .merchantCode(null)
                .status(merchant.getStatus())
                .statusDescription(merchant.getStatusDescription())
                .kybStatus(progress.getKybStatus())
                .kybStatusDescription(progress.getKybStatusDescription())
                .stage(progress.getStage().name())
                .effectiveStatus(progress.getEffectiveStatus().name())
                .features(progress.getFeatures())
                .documentCount(counts.getDocuments())
                .documentsAwaitingReview(counts.getDocumentsAwaitingReview())
                .peopleCount(counts.getPeople())
                .userCount(counts.getUsers())
                .createdBy(createdBy)
                .createdAt(merchant.getCreatedAt())
                .updatedAt(merchant.getUpdatedAt())
                .build();
    }

    /** A feature as the list shows it: code and status only. */
    public MerchantFeatureResponse toFeatureSummaryResponse(final OrganisationProduct feature) {
        return MerchantFeatureResponse.builder().feature(featureOf(feature)).status(feature.getStatus()).build();
    }

    /** A feature as the profile shows it, with its status description. */
    public MerchantFeatureResponse toFeatureDetailResponse(final OrganisationProduct feature) {
        return MerchantFeatureResponse.builder().feature(featureOf(feature)).status(feature.getStatus())
                .statusDescription(feature.getStatusDescription()).synced(false).build();
    }

    /** The API's feature name ({@code COLLECTION}) for a row stored under its product code ({@code PSP_COLLECTION}). */
    private static MerchantFeature featureOf(final OrganisationProduct feature) {
        String productCode = feature.getProduct().getCode();
        return MerchantFeature.fromProductCode(productCode)
                .orElseThrow(() -> new IllegalArgumentException("Not a merchant feature: " + productCode));
    }

    /** The merchant as the payment services receive it; call it inside the transaction, as its currency loads lazily. */
    public MerchantSyncRequest toSyncRequest(final Organisation merchant) {
        Country country = merchant.getCountry();
        return MerchantSyncRequest.builder()
                .organisationId(merchant.getId())
                .tradingName(merchant.getTradingName())
                .email(merchant.getEmail())
                .countryId(country.getId())
                .countryCode(country.getCountryCode().trim())
                .currencyCode(country.getCurrency().getCurrencyCode().trim())
                .identityStatus(merchant.getStatus())
                .build();
    }
}
