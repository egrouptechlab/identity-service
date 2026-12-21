package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.DocumentOwnerType;

import com.stride.identity.merchant.dto.MerchantOptionsResponse;
import com.stride.identity.merchant.dto.MerchantOptionsResponse.Option;
import com.stride.identity.merchant.model.MerchantReferenceCodes;
import com.stride.identity.platform.person.PersonIdTypes;
import com.stride.identity.platform.reference.CountryRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

/**
 * {@code GET /merchants/options}: the choices the portal's capture forms offer. Countries come
 * from Identity's catalogue; the other choices are fixed merchant reference codes.
 */
@Service
@RequiredArgsConstructor
public class MerchantOptionsService {

    private final CountryRepository countryRepository;

    /** Keys of {@link MerchantOptionsResponse#getDocumentTypes()}: the document owner type in lower case. */
    static final String ORGANISATION_DOCUMENTS = "organisation";
    static final String PERSON_DOCUMENTS = "person";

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
            new Option(PersonIdTypes.NATIONAL_ID, "National ID"),
            new Option(PersonIdTypes.PASSPORT, "Passport"),
            new Option(PersonIdTypes.ALIEN_ID, "Alien ID"));

    private static final List<Option> ORGANISATION_DOCUMENT_TYPES = List.of(
            new Option(MerchantReferenceCodes.CERTIFICATE_OF_INCORPORATION, "Certificate of incorporation"),
            new Option(MerchantReferenceCodes.CR12, "CR12 (directors and shareholders)"),
            new Option(MerchantReferenceCodes.KRA_PIN_CERTIFICATE, "KRA PIN certificate"),
            new Option(MerchantReferenceCodes.BUSINESS_PERMIT, "Business permit"),
            new Option(MerchantReferenceCodes.BANK_LETTER, "Bank letter"),
            new Option(MerchantReferenceCodes.MEMORANDUM_AND_ARTICLES, "Memorandum and articles"));

    private static final List<Option> PERSON_DOCUMENT_TYPES = List.of(
            new Option(PersonIdTypes.NATIONAL_ID, "National ID"),
            new Option(PersonIdTypes.PASSPORT, "Passport"),
            new Option(MerchantReferenceCodes.KRA_PIN_CERTIFICATE, "KRA PIN certificate"));

    private static final Map<String, List<Option>> DOCUMENT_TYPES = Map.of(
            ORGANISATION_DOCUMENTS, ORGANISATION_DOCUMENT_TYPES,
            PERSON_DOCUMENTS, PERSON_DOCUMENT_TYPES);

    public MerchantOptionsResponse options() {
        List<Option> countryOptions = countryRepository.findByDeletedFalseOrderByCountryCodeAsc().stream()
                .map(country -> new Option(country.getCountryCode(), country.getName()))
                .toList();
        return MerchantOptionsResponse.builder()
                .countries(countryOptions)
                .organisationTypes(ORGANISATION_TYPES)
                .addressTypes(ADDRESS_TYPES)
                .relationships(RELATIONSHIPS)
                .idTypes(ID_TYPES)
                .documentTypes(DOCUMENT_TYPES)
                .build();
    }

    public boolean permitsDocumentType(DocumentOwnerType ownerType, String documentType) {
        List<Option> allowed = DOCUMENT_TYPES.get(ownerType.name().toLowerCase(Locale.ROOT));
        return allowed != null && allowed.stream().anyMatch(option -> option.getCode().equals(documentType));
    }
}
