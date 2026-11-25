package com.stride.identity.platform.person;

import com.stride.identity.shared.util.TextValues;
import org.springframework.stereotype.Component;

/** Converts person records: {@link NewPerson} details into a new {@code person} row, and a person into a display name. */
@Component
public class PersonMapper {

    /**
     * @param idNumber    already normalised (no spaces, upper case), or {@code null}
     * @param phone       already trimmed, or {@code null}
     * @param email       already trimmed and in lower case, or {@code null}
     * @param countryCode the country the ID document was issued in
     */
    public Person toNewPerson(final NewPerson details, final String idNumber, final String phone, final String email,
                              final String countryCode) {
        Person person = new Person();
        person.setFirstName(details.firstName().trim());
        person.setMiddleName(TextValues.trimOrNull(details.middleName()));
        person.setLastName(details.lastName().trim());
        person.setIdType(details.idType());
        person.setIdNumber(idNumber);
        person.setIdCountryCode(idNumber == null ? null : countryCode);
        person.setPhoneNumber(phone);
        person.setEmail(email);
        return person;
    }

    /** "First Last", as shown wherever a person is named. */
    public String toFullName(final Person person) {
        return person.getFirstName() + " " + person.getLastName();
    }
}
