package com.stride.identity.platform.person;

import com.stride.identity.shared.util.TextNormaliser;
import org.springframework.stereotype.Component;

/** Converts {@link NewPerson} details into a new {@code person} row. */
@Component
public class PersonMapper {

    /**
     * @param idNumber    already normalised (no spaces, upper case), or {@code null}
     * @param phone       already trimmed, or {@code null}
     * @param email       already trimmed and in lower case, or {@code null}
     * @param countryCode the country the ID document was issued in, or {@code null} without one
     */
    public Person toNewPerson(NewPerson details, String idNumber, String phone, String email,
            String countryCode) {
        Person person = new Person();
        person.setFirstName(details.getFirstName().trim());
        person.setMiddleName(TextNormaliser.trimOrNull(details.getMiddleName()));
        person.setLastName(details.getLastName().trim());
        person.setGender(details.getGender() == null ? null : details.getGender().name());
        person.setIdType(details.getIdType());
        person.setIdNumber(idNumber);
        person.setIdCountryCode(idNumber == null ? null : countryCode);
        person.setPhoneNumber(phone);
        person.setEmail(email);
        return person;
    }
}
