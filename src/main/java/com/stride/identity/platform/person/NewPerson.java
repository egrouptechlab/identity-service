package com.stride.identity.platform.person;

/**
 * The details needed to find or create a person, as any module collects them. Values are as
 * entered; {@link PersonService} cleans them (trims, lower-cases emails, normalises ID numbers).
 */
public record NewPerson(String firstName, String middleName, String lastName, String idType, String idNumber,
                        String phoneNumber, String email) {
}
