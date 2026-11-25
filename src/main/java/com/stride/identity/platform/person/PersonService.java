package com.stride.identity.platform.person;

import com.stride.identity.shared.util.TextValues;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Finds a person, or creates them. A person is the same real person across every organisation
 * and product, so an existing row is reused when it matches, in this order:
 *
 * <ol>
 *     <li>ID document (country, type and number);</li>
 *     <li>phone number;</li>
 *     <li>email.</li>
 * </ol>
 */
@Service
@RequiredArgsConstructor
public class PersonService {

    private final PersonRepository personRepository;
    private final PersonMapper personMapper;

    /** @param countryCode the country the ID document was issued in */
    public Person findOrCreate(final NewPerson input, final String countryCode) {
        String idNumber = TextValues.normaliseIdNumber(input.idNumber());
        String phone = TextValues.trimOrNull(input.phoneNumber());
        String email = TextValues.lowerCaseOrNull(input.email());
        return findExisting(input.idType(), idNumber, phone, email, countryCode)
                .orElseGet(() -> personRepository.saveAndFlush(personMapper.toNewPerson(input, idNumber, phone, email, countryCode)));
    }

    private Optional<Person> findExisting(final String idType, final String idNumber, final String phone, final String email,
                                          final String countryCode) {
        Optional<Person> byIdDocument = idType == null || idNumber == null ? Optional.empty()
                : personRepository.findFirstByIdCountryCodeAndIdTypeAndIdNumberAndDeletedFalse(countryCode, idType, idNumber);
        return byIdDocument
                .or(() -> phone == null ? Optional.empty() : personRepository.findFirstByPhoneNumberAndDeletedFalse(phone))
                .or(() -> email == null ? Optional.empty() : personRepository.findFirstByEmailAndDeletedFalse(email));
    }
}
