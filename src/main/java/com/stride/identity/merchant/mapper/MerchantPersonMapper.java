package com.stride.identity.merchant.mapper;

import com.stride.identity.merchant.dto.MerchantCaptureRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.platform.person.NewPerson;
import com.stride.identity.platform.person.Person;
import com.stride.identity.shared.util.TextValues;
import org.springframework.stereotype.Component;

/**
 * Converts the people linked to a merchant: capture input into {@link NewPerson} details and new
 * {@code organisation_person} rows, and a link into the profile DTO.
 */
@Component
public class MerchantPersonMapper {


    /** The capture form's person, as the details {@code PersonService} finds or creates a person from. */
    public NewPerson toNewPersonDetails(final MerchantCaptureRequest.Person input) {
        return NewPerson.builder()
                .firstName(input.getFirstName())
                .middleName(input.getMiddleName())
                .lastName(input.getLastName())
                .idType(input.getIdType())
                .idNumber(input.getIdNumber())
                .phoneNumber(input.getPhoneNumber())
                .email(input.getEmail())
                .build();
    }

    /** The link saying how {@code person} relates to the merchant (director, owner...). */
    public OrganisationPerson toNewPersonLink(final long merchantId, final Person person, final MerchantCaptureRequest.Person input) {
        OrganisationPerson link = new OrganisationPerson();
        link.setOrganisationId(merchantId);
        link.setPerson(person);
        link.setRelationship(input.getRelationship());
        link.setPositionTitle(TextValues.trimOrNull(input.getPositionTitle()));
        return link;
    }

    public MerchantProfileResponse.PersonLink toPersonLinkResponse(final OrganisationPerson link) {
        Person person = link.getPerson();
        return MerchantProfileResponse.PersonLink.builder()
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

}
