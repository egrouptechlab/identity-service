package com.stride.onboarding.merchant.mapper;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.model.OrganisationPerson;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.shared.util.TextValues;
import org.springframework.stereotype.Component;

/**
 * Converts the people linked to a merchant: request input into new {@code person} and
 * {@code organisation_person} rows, and a link into the profile DTO.
 */
@Component
public class MerchantPersonMapper {

    /**
     * @param idNumber    already normalised (no spaces, upper case), or {@code null}
     * @param phone       already trimmed, or {@code null}
     * @param email       already trimmed and in lower case, or {@code null}
     * @param countryCode the merchant's country, taken as the ID document's country
     */
    public Person toNewPerson(final MerchantCaptureRequest.Person input, final String idNumber, final String phone,
                              final String email, final String countryCode) {
        Person person = new Person();
        person.setFirstName(input.firstName().trim());
        person.setMiddleName(TextValues.trimOrNull(input.middleName()));
        person.setLastName(input.lastName().trim());
        person.setIdType(input.idType());
        person.setIdNumber(idNumber);
        person.setIdCountryCode(idNumber == null ? null : countryCode);
        person.setPhoneNumber(phone);
        person.setEmail(email);
        return person;
    }

    /** The link saying how {@code person} relates to the merchant (director, owner...). */
    public OrganisationPerson toNewPersonLink(final long merchantId, final Person person, final MerchantCaptureRequest.Person input) {
        OrganisationPerson link = new OrganisationPerson();
        link.setOrganisationId(merchantId);
        link.setPerson(person);
        link.setRelationship(input.relationship());
        link.setPositionTitle(TextValues.trimOrNull(input.positionTitle()));
        return link;
    }

    public MerchantProfileDto.PersonLink toPersonLinkDto(final OrganisationPerson link) {
        Person person = link.getPerson();
        return MerchantProfileDto.PersonLink.builder()
                .linkId(link.getId())
                .personId(person.getId())
                .relationship(link.getRelationship())
                .positionTitle(link.getPositionTitle())
                .firstName(person.getFirstName())
                .middleName(person.getMiddleName())
                .lastName(person.getLastName())
                .idType(person.getIdType())
                .idNumber(person.getIdNumber())
                .phoneNumber(person.getPhoneNumber())
                .email(person.getEmail())
                .build();
    }

    /** "First Last", as shown wherever a person is named. */
    public String toFullName(final Person person) {
        return person.getFirstName() + " " + person.getLastName();
    }
}
