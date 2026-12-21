package com.stride.identity.merchant.service;

import com.stride.identity.platform.person.PersonService;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.mapper.MerchantAddressMapper;
import com.stride.identity.merchant.mapper.MerchantPersonMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationAddress;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.platform.person.Person;
import com.stride.identity.platform.reference.CountryRepository;
import com.stride.identity.platform.organisation.OrganisationAddressRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditFields;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.audit.AuditEntry;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.shared.util.DbTime;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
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

    /** Saves the address of this type. An existing one is updated in place, since the database allows one row per type. */
    @Transactional
    public MerchantProfileResponse saveAddress(long merchantId, MerchantCaptureRequest.Address input, AccessSession actor) {
        Organisation merchant = merchantLookup.require(merchantId);
        MerchantInputValidator.requireAddressType("addressType", input.getAddressType());
        Country country = countryRepository.findByCountryCodeAndDeletedFalse(input.getCountryCode())
                .orElseThrow(() -> ValidationException.field("countryCode", "Choose a supported country."));

        OrganisationAddress address = findAddressOfType(merchantId, input.getAddressType())
                .map(existing -> applyChanges(existing, input, country))
                .orElseGet(() -> addressMapper.toNewAddress(merchantId, input, country));
        address = addressRepository.saveAndFlush(address);
        markUpdated(merchant);
        recordAudit(AuditAction.ADDRESS_SAVED, merchantId, address.getId(), actor);
        return profileService.get(merchantId);
    }

    @Transactional
    public MerchantProfileResponse addPerson(long merchantId, MerchantCaptureRequest.Person input, AccessSession actor) {
        Organisation merchant = merchantLookup.require(merchantId);
        MerchantInputValidator.requirePersonCodes("", input);
        Person person = personService.findOrCreate(personMapper.toNewPersonDetails(input), merchant.getCountry().getCountryCode());
        requireNewRelationship(merchantId, person.getId(), input.getRelationship());

        OrganisationPerson link = organisationPersonRepository.saveAndFlush(personMapper.toNewPersonLink(merchantId, person, input));
        markUpdated(merchant);
        recordAudit(AuditAction.PERSON_ADDED, merchantId, link.getId(), actor);
        return profileService.get(merchantId);
    }

    /** Unlinks a person from the merchant. The last linked person can't be removed. */
    @Transactional
    public void removePerson(long merchantId, long linkId, AccessSession actor) {
        Organisation merchant = merchantLookup.require(merchantId);
        OrganisationPerson link = organisationPersonRepository.findByIdAndOrganisationIdAndDeletedFalse(linkId, merchantId)
                .orElseThrow(() -> new NotFoundException("Merchant person link not found."));
        if (organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(merchantId).size() <= 1) {
            throw ValidationException.field("person", "A merchant needs at least one linked person.");
        }
        link.setDeleted(true);
        link.setUpdatedAt(DbTime.now(clock));
        organisationPersonRepository.save(link);
        markUpdated(merchant);
        recordAudit(AuditAction.PERSON_REMOVED, merchantId, link.getId(), actor);
    }

    private Optional<OrganisationAddress> findAddressOfType(long merchantId, String addressType) {
        return addressRepository.findByOrganisationIdAndDeletedFalseOrderByIdAsc(merchantId).stream()
                .filter(address -> address.getAddressType().equals(addressType))
                .findFirst();
    }

    private OrganisationAddress applyChanges(OrganisationAddress address, MerchantCaptureRequest.Address input, Country country) {
        addressMapper.updateAddress(address, input, country);
        address.setUpdatedAt(DbTime.now(clock));
        return address;
    }

    private void requireNewRelationship(long merchantId, long personId, String relationship) {
        boolean alreadyLinked = organisationPersonRepository.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(merchantId).stream()
                .anyMatch(link -> link.getPerson().getId().equals(personId) && link.getRelationship().equals(relationship));
        if (alreadyLinked) {
            throw ValidationException.duplicate("person", "This person already has that relationship at the merchant.");
        }
    }

    private void markUpdated(Organisation merchant) {
        merchant.setUpdatedAt(DbTime.now(clock));
        organisationRepository.save(merchant);
    }

    private void recordAudit(AuditAction action, long merchantId, long linkId, AccessSession actor) {
        auditWriter.record(AuditEntry.performedBy(actor)
                .action(action)
                .aboutMerchant(merchantId)
                .newValues(Map.of(AuditFields.LINK_ID, linkId))
                .build());
    }
}
