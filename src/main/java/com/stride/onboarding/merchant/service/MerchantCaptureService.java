package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.mapper.MerchantAddressMapper;
import com.stride.onboarding.merchant.mapper.MerchantMapper;
import com.stride.onboarding.merchant.mapper.MerchantPersonMapper;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.merchant.repository.CountryRepository;
import com.stride.onboarding.merchant.repository.OrganisationAddressRepository;
import com.stride.onboarding.merchant.repository.OrganisationPersonRepository;
import com.stride.onboarding.merchant.repository.OrganisationProductRepository;
import com.stride.onboarding.merchant.repository.OrganisationRepository;
import com.stride.onboarding.merchant.repository.ProductRepository;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.audit.Auditable;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.exception.DuplicateMerchantException;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.model.Country;
import com.stride.onboarding.shared.util.DbTime;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code POST /merchants} (ONB-02): creates the merchant, its pending KYB row, its addresses and
 * its linked people in one transaction. The merchant starts {@code PENDING} until KYB is approved.
 */
@Service
@RequiredArgsConstructor
public class MerchantCaptureService {

    private final OrganisationRepository organisationRepository;
    private final OrganisationAddressRepository addressRepository;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final PersonService personService;
    private final OrganisationProductRepository organisationProductRepository;
    private final CountryRepository countryRepository;
    private final ProductRepository productRepository;
    private final MerchantProfileService profileService;
    private final MerchantMapper merchantMapper;
    private final MerchantAddressMapper addressMapper;
    private final MerchantPersonMapper personMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;

    @Auditable
    @Transactional
    public MerchantProfileDto create(final MerchantCaptureRequest request, final AccessSession actor) {
        validateCodes(request);
        Country country = requireCountry("country_code", request.countryCode());
        requireUniqueRegistration(country, request.registrationNumber().trim());

        Instant now = DbTime.now(clock);
        Organisation merchant = saveMerchant(request, country, now);
        startKyb(merchant.getId(), now);
        saveAddresses(merchant.getId(), request);
        savePeople(merchant.getId(), request);
        recordCreation(merchant, actor);
        return profileService.get(merchant.getId());
    }

    private static void validateCodes(final MerchantCaptureRequest request) {
        MerchantInputValidator.requireOrganisationType("organisation_type", request.organisationType());
        MerchantInputValidator.requireDistinctAddressTypes(request.addresses());
        request.people().forEach(person -> MerchantInputValidator.requirePersonCodes("people.", person));
    }

    private Country requireCountry(final String field, final String countryCode) {
        return countryRepository.findByCountryCodeAndDeletedFalse(countryCode)
                .orElseThrow(() -> ValidationException.field(field, "Choose a supported country."));
    }

    /** A registration number belongs to one merchant per country; the existing merchant's id is returned on a clash. */
    private void requireUniqueRegistration(final Country country, final String registrationNumber) {
        organisationRepository.findFirstByCountry_IdAndRegistrationNumberAndDeletedFalse(country.getId(), registrationNumber)
                .ifPresent(existing -> {
                    throw new DuplicateMerchantException(existing.getId());
                });
    }

    private Organisation saveMerchant(final MerchantCaptureRequest request, final Country country, final Instant now) {
        return organisationRepository.saveAndFlush(merchantMapper.toNewMerchant(request, country, now));
    }

    /** KYB is the merchant's {@code psp}/{@code MERCHANT} product row, starting {@code PENDING}. */
    private void startKyb(final long merchantId, final Instant now) {
        var pspProduct = productRepository.findByCodeAndDeletedFalse(MerchantCodes.PSP_PRODUCT)
                .orElseThrow(() -> new IllegalStateException("Required psp product is not provisioned"));
        organisationProductRepository.save(merchantMapper.toNewKybRecord(merchantId, pspProduct, now));
    }

    private void saveAddresses(final long merchantId, final MerchantCaptureRequest request) {
        for (MerchantCaptureRequest.Address input : request.addresses()) {
            Country country = requireCountry("addresses.country_code", input.countryCode());
            addressRepository.save(addressMapper.toNewAddress(merchantId, input, country));
        }
    }

    private void savePeople(final long merchantId, final MerchantCaptureRequest request) {
        Set<String> personAndRelationshipPairs = new HashSet<>();
        for (MerchantCaptureRequest.Person input : request.people()) {
            Person person = personService.findOrCreate(input, request.countryCode());
            if (!personAndRelationshipPairs.add(person.getId() + ":" + input.relationship())) {
                throw ValidationException.field("people", "The same person and relationship was entered twice.");
            }
            organisationPersonRepository.save(personMapper.toNewPersonLink(merchantId, person, input));
        }
    }

    private void recordCreation(final Organisation merchant, final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(AuditAction.MERCHANT_CREATED)
                .aboutMerchant(merchant.getId())
                .newValues(Map.of(AuditFields.ID, merchant.getId(), AuditFields.STATUS, merchant.getStatus()))
                .build());
    }
}
