package com.stride.identity.merchant.service;

import com.stride.identity.platform.person.PersonService;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.mapper.MerchantAddressMapper;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.merchant.mapper.MerchantPersonMapper;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.organisation.OrganisationAddressRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.reference.ProductRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.merchant.exception.DuplicateMerchantException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.shared.util.DbTime;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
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
    private final MerchantSyncService merchantSyncService;
    private final Clock clock;

    @Transactional
    public MerchantProfileResponse create(final MerchantCaptureRequest request, final AccessSession actor) {
        validateCodes(request);
        Country country = requireCountry("countryCode", request.getCountryCode());
        requireUniqueRegistration(country, request.getRegistrationNumber().trim());

        Instant now = DbTime.now(clock);
        Organisation merchant = saveMerchant(request, country, now);
        startKyb(merchant.getId(), now);
        saveAddresses(merchant.getId(), request);
        savePeople(merchant.getId(), request);
        recordCreation(merchant, actor);
        merchantSyncService.sendAfterCommit(merchant);
        return profileService.get(merchant.getId());
    }

    private static void validateCodes(final MerchantCaptureRequest request) {
        MerchantInputValidator.requireOrganisationType("organisationType", request.getOrganisationType());
        MerchantInputValidator.requireDistinctAddressTypes(request.getAddresses());
        List<MerchantCaptureRequest.Person> people = request.getPeople();
        for (int index = 0; index < people.size(); index++) {
            MerchantInputValidator.requirePersonCodes("people." + index + ".", people.get(index));
        }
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
        List<MerchantCaptureRequest.Address> addresses = request.getAddresses();
        for (int index = 0; index < addresses.size(); index++) {
            MerchantCaptureRequest.Address input = addresses.get(index);
            Country country = requireCountry("addresses." + index + ".countryCode", input.getCountryCode());
            addressRepository.save(addressMapper.toNewAddress(merchantId, input, country));
        }
    }

    private void savePeople(final long merchantId, final MerchantCaptureRequest request) {
        Set<String> personAndRelationshipPairs = new HashSet<>();
        for (MerchantCaptureRequest.Person input : request.getPeople()) {
            Person person = personService.findOrCreate(personMapper.toNewPersonDetails(input), request.getCountryCode());
            if (!personAndRelationshipPairs.add(person.getId() + ":" + input.getRelationship())) {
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
