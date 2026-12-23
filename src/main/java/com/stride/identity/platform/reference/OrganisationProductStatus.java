package com.stride.identity.platform.reference;

/**
 * Status of an organisation's link to a product
 * ({@link com.stride.identity.platform.organisation.OrganisationProduct}): the KYB row ({@code PENDING}, then
 * {@code ACTIVE} or {@code REJECTED}) and the merchant's features ({@code ACTIVE} or {@code SUSPENDED}). Stored by name.
 */
public enum OrganisationProductStatus {
    PENDING,
    ACTIVE,
    SUSPENDED,
    REJECTED
}
