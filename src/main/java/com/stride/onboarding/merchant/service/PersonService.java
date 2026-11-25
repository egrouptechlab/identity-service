package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.MerchantCaptureRequest;
import com.stride.onboarding.merchant.mapper.MerchantPersonMapper;
import com.stride.onboarding.merchant.model.Person;
import com.stride.onboarding.merchant.repository.PersonRepository;
import com.stride.onboarding.shared.util.TextValues;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Finds the person a capture form describes, or creates them. A person is the same real person
 * across merchants, so an existing row is reused when it matches, in this order:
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
    private final MerchantPersonMapper personMapper;

    /** @param countryCode the merchant's country, which is taken as the ID document's country */
    public Person findOrCreate(final MerchantCaptureRequest.Person input, final String countryCode) {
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
