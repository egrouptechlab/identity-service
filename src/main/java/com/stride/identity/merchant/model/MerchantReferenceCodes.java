package com.stride.identity.merchant.model;

import com.stride.identity.platform.organisation.Organisation;

import java.util.Set;
import lombok.experimental.UtilityClass;

/** Codes offered in the merchant capture forms, and the sets a request is validated against. */
@UtilityClass
public class MerchantReferenceCodes {

    // Organisation types
    public static final String PRIVATE_COMPANY = "PRIVATE_COMPANY";
    public static final String PUBLIC_COMPANY = "PUBLIC_COMPANY";
    public static final String SOLE_PROPRIETORSHIP = "SOLE_PROPRIETORSHIP";
    public static final String PARTNERSHIP = "PARTNERSHIP";
    public static final String NGO = "NGO";
    public static final Set<String> ORGANISATION_TYPES = Set.of(PRIVATE_COMPANY, PUBLIC_COMPANY, SOLE_PROPRIETORSHIP, PARTNERSHIP, NGO);

    // Address types
    public static final String REGISTERED = "REGISTERED";
    public static final String OPERATING = "OPERATING";
    public static final String POSTAL = "POSTAL";
    public static final Set<String> ADDRESS_TYPES = Set.of(REGISTERED, OPERATING, POSTAL);

    // How a person relates to the merchant
    public static final String DIRECTOR = "DIRECTOR";
    public static final String BENEFICIAL_OWNER = "BENEFICIAL_OWNER";
    public static final String SIGNATORY = "SIGNATORY";
    public static final String CONTACT = "CONTACT";
    public static final Set<String> RELATIONSHIPS = Set.of(DIRECTOR, BENEFICIAL_OWNER, SIGNATORY, CONTACT);

    // Identity document types
    public static final String NATIONAL_ID = "NATIONAL_ID";
    public static final String PASSPORT = "PASSPORT";
    public static final String ALIEN_ID = "ALIEN_ID";
    public static final Set<String> ID_TYPES = Set.of(NATIONAL_ID, PASSPORT, ALIEN_ID);

    // KYB document types
    public static final String CERTIFICATE_OF_INCORPORATION = "CERTIFICATE_OF_INCORPORATION";
    public static final String CR12 = "CR12";
    public static final String KRA_PIN_CERTIFICATE = "KRA_PIN_CERTIFICATE";
    public static final String BUSINESS_PERMIT = "BUSINESS_PERMIT";
    public static final String BANK_LETTER = "BANK_LETTER";
    public static final String MEMORANDUM_AND_ARTICLES = "MEMORANDUM_AND_ARTICLES";

}
