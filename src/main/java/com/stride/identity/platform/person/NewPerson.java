package com.stride.identity.platform.person;

import lombok.Builder;
import lombok.Value;

/**
 * The details needed to find or create a person, as any module collects them. Values are as
 * entered; {@link PersonService} cleans them (trims, lower-cases emails, normalises ID numbers).
 */
@Value
@Builder
public class NewPerson {
    String firstName;
    String middleName;
    String lastName;
    Gender gender;
    String idType;
    String idNumber;
    String phoneNumber;
    String email;
}
