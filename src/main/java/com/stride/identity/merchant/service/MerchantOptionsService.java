package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.DocumentOwnerType;

import com.stride.identity.merchant.dto.MerchantOptionsResponse;
import com.stride.identity.merchant.dto.MerchantOptionsResponse.Option;
import com.stride.identity.merchant.model.MerchantReferenceCodes;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * {@code GET /merchants/options}: the choices the portal's capture forms offer. Fixed here until
 * an identity reference catalogue owns these values.
 */
@Service
public class MerchantOptionsService {

    /** Keys of {@link MerchantOptionsResponse#documentTypes()}: the document owner type in lower case. */
    static final String ORGANISATION_DOCUMENTS = "organisation";
    static final String PERSON_DOCUMENTS = "person";

    private static final List<Option> COUNTRIES = List.of(
            new Option("KE", "Kenya"),
            new Option("UG", "Uganda"),
            new Option("TZ", "Tanzania"),
            new Option("RW", "Rwanda"));

    private static final List<Option> ORGANISATION_TYPES = List.of(
            new Option(MerchantReferenceCodes.PRIVATE_COMPANY, "Private limited company"),
            new Option(MerchantReferenceCodes.PUBLIC_COMPANY, "Public company"),
            new Option(MerchantReferenceCodes.SOLE_PROPRIETORSHIP, "Sole proprietorship"),
            new Option(MerchantReferenceCodes.PARTNERSHIP, "Partnership"),
            new Option(MerchantReferenceCodes.NGO, "Non-governmental organisation"));

    private static final List<Option> ADDRESS_TYPES = List.of(
            new Option(MerchantReferenceCodes.REGISTERED, "Registered office"),
            new Option(MerchantReferenceCodes.OPERATING, "Operating address"),
            new Option(MerchantReferenceCodes.POSTAL, "Postal address"));

    private static final List<Option> RELATIONSHIPS = List.of(
            new Option(MerchantReferenceCodes.DIRECTOR, "Director"),
            new Option(MerchantReferenceCodes.BENEFICIAL_OWNER, "Beneficial owner"),
            new Option(MerchantReferenceCodes.SIGNATORY, "Signatory"),
            new Option(MerchantReferenceCodes.CONTACT, "Contact person"));

    private static final List<Option> ID_TYPES = List.of(
            new Option(MerchantReferenceCodes.NATIONAL_ID, "National ID"),
            new Option(MerchantReferenceCodes.PASSPORT, "Passport"),
            new Option(MerchantReferenceCodes.ALIEN_ID, "Alien ID"));

    private static final List<Option> ORGANISATION_DOCUMENT_TYPES = List.of(
            new Option(MerchantReferenceCodes.CERTIFICATE_OF_INCORPORATION, "Certificate of incorporation"),
            new Option(MerchantReferenceCodes.CR12, "CR12 (directors and shareholders)"),
            new Option(MerchantReferenceCodes.KRA_PIN_CERTIFICATE, "KRA PIN certificate"),
            new Option(MerchantReferenceCodes.BUSINESS_PERMIT, "Business permit"),
            new Option(MerchantReferenceCodes.BANK_LETTER, "Bank letter"),
            new Option(MerchantReferenceCodes.MEMORANDUM_AND_ARTICLES, "Memorandum and articles"));

    private static final List<Option> PERSON_DOCUMENT_TYPES = List.of(
            new Option(MerchantReferenceCodes.NATIONAL_ID, "National ID"),
            new Option(MerchantReferenceCodes.PASSPORT, "Passport"),
            new Option(MerchantReferenceCodes.KRA_PIN_CERTIFICATE, "KRA PIN certificate"));

    private static final MerchantOptionsResponse OPTIONS = new MerchantOptionsResponse(COUNTRIES, ORGANISATION_TYPES, ADDRESS_TYPES,
            RELATIONSHIPS, ID_TYPES, Map.of(ORGANISATION_DOCUMENTS, ORGANISATION_DOCUMENT_TYPES, PERSON_DOCUMENTS, PERSON_DOCUMENT_TYPES));

    public MerchantOptionsResponse options() {
        return OPTIONS;
    }

    public boolean permitsDocumentType(final DocumentOwnerType ownerType, final String documentType) {
        List<Option> allowed = OPTIONS.documentTypes().get(ownerType.name().toLowerCase(Locale.ROOT));
        return allowed != null && allowed.stream().anyMatch(option -> option.code().equals(documentType));
    }
}
