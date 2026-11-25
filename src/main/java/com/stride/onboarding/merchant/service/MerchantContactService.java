package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.mapper.MerchantAddressMapper;
import com.stride.onboarding.merchant.mapper.MerchantPersonMapper;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.model.OrganisationAddress;
import com.stride.onboarding.merchant.model.OrganisationPerson;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.merchant.repository.CountryRepository;
import com.stride.onboarding.merchant.repository.OrganisationAddressRepository;
import com.stride.onboarding.merchant.repository.OrganisationPersonRepository;
import com.stride.onboarding.merchant.repository.OrganisationRepository;
import com.stride.onboarding.shared.audit.AuditAction;
import com.stride.onboarding.shared.audit.AuditFields;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.dto.AuditEntry;
import com.stride.onboarding.shared.exception.NotFoundException;
import com.stride.onboarding.shared.exception.ValidationException;
import com.stride.onboarding.shared.model.Country;
import com.stride.onboarding.shared.util.DbTime;
import java.time.Clock;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Edits a captured merchant's addresses and linked people. Each change updates the merchant's {@code updated_at}. */
@Service
@RequiredArgsConstructor
public class MerchantContactService {

    private final MerchantLookup merchantLookup;
    private final OrganisationRepository organisationRepository;
    private final OrganisationAddressRepository addressRepository;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final PersonService personService;
    private final CountryRepository countryRepository;
    private final MerchantProfileService profileService;
    private final MerchantAddressMapper addressMapper;
    private final MerchantPersonMapper personMapper;
    private final AuditWriter auditWriter;
    private final Clock clock;

    /** Saves the address of this type, replacing any existing one of the same type. */
    @Transactional
    public MerchantProfileDto saveAddress(final long merchantId, final MerchantCaptureRequest.Address input, final AccessSession actor) {
        Organisation merchant = merchantLookup.require(merchantId);
        MerchantInputValidator.requireAddressType("address_type", input.addressType());
        Country country = countryRepository.findByCountryCodeAndDeletedFalse(input.countryCode())
                .orElseThrow(() -> ValidationException.field("country_code", "Choose a supported country."));

        removeAddressesOfType(merchantId, input.addressType());
        OrganisationAddress address = addressRepository.saveAndFlush(addressMapper.toNewAddress(merchantId, input, country));
        markUpdated(merchant);
        recordAudit(AuditAction.ADDRESS_SAVED, merchantId, address.getId(), actor);
        return profileService.get(merchantId);
    }

    @Transactional
    public MerchantProfileDto addPerson(final long merchantId, final MerchantCaptureRequest.Person input, final AccessSession actor) {
        Organisation merchant = merchantLookup.require(merchantId);
        MerchantInputValidator.requirePersonCodes("", input);
        Person person = personService.findOrCreate(input, merchant.getCountry().getCountryCode());
        requireNewRelationship(merchantId, person.getId(), input.relationship());

        OrganisationPerson link = organisationPersonRepository.saveAndFlush(personMapper.toNewPersonLink(merchantId, person, input));
        markUpdated(merchant);
        recordAudit(AuditAction.PERSON_ADDED, merchantId, link.getId(), actor);
        return profileService.get(merchantId);
    }

    /** Unlinks a person from the merchant. The last linked person can't be removed. */
    @Transactional
    public void removePerson(final long merchantId, final long linkId, final AccessSession actor) {
        Organisation merchant = merchantLookup.require(merchantId);
        OrganisationPerson link = organisationPersonRepository.findByIdAndOrganisationIdAndDeletedFalse(linkId, merchantId)
                .orElseThrow(() -> new NotFoundException("Merchant person link not found."));
        if (organisationPersonRepository.findActiveForMerchant(merchantId).size() <= 1) {
            throw ValidationException.field("person", "A merchant needs at least one linked person.");
        }
        link.setDeleted(true);
        organisationPersonRepository.save(link);
        markUpdated(merchant);
        recordAudit(AuditAction.PERSON_REMOVED, merchantId, link.getId(), actor);
    }

    private void removeAddressesOfType(final long merchantId, final String addressType) {
        addressRepository.findByOrganisationIdAndDeletedFalseOrderByIdAsc(merchantId).stream()
                .filter(address -> address.getAddressType().equals(addressType))
                .forEach(address -> address.setDeleted(true));
    }

    private void requireNewRelationship(final long merchantId, final long personId, final String relationship) {
        boolean alreadyLinked = organisationPersonRepository.findActiveForMerchant(merchantId).stream()
                .anyMatch(link -> link.getPerson().getId().equals(personId) && link.getRelationship().equals(relationship));
        if (alreadyLinked) {
            throw ValidationException.duplicate("person", "This person already has that relationship at the merchant.");
        }
    }

    private void markUpdated(final Organisation merchant) {
        merchant.setUpdatedAt(DbTime.now(clock));
        organisationRepository.save(merchant);
    }

    private void recordAudit(final AuditAction action, final long merchantId, final long linkId, final AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .aboutMerchant(merchantId)
                .newValues(Map.of(AuditFields.LINK_ID, linkId))
                .build());
    }
}
