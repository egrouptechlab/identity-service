package com.stride.identity.platform.person;

import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.TextValues;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Finds, creates and edits people. A person is the same real person across every organisation and
 * product, so one {@code person} row is shared by merchant contacts, merchant users, back-office
 * users and customers, and every module goes through these rules.
 */
@Service
@RequiredArgsConstructor
public class PersonService {

    private final PersonRepository personRepository;
    private final PersonMapper personMapper;

    /**
     * A person linked to a merchant (director, owner, contact): reuses an existing row matched, in
     * order, by ID document (country, type and number), phone number, then email.
     *
     * @param countryCode the country the ID document was issued in
     */
    public Person findOrCreate(final NewPerson input, final String countryCode) {
        String idNumber = TextValues.normaliseIdNumber(input.getIdNumber());
        String phone = TextValues.trimOrNull(input.getPhoneNumber());
        String email = TextValues.lowerCaseOrNull(input.getEmail());
        return findByIdDocument(input.getIdType(), idNumber, countryCode)
                .or(() -> findByPhone(phone))
                .or(() -> findByEmail(email))
                .orElseGet(() -> personRepository.saveAndFlush(personMapper.toNewPerson(input, idNumber, phone, email, countryCode)));
    }

    /**
     * A person who will hold a sign-in account: reuses the person with this email, otherwise creates
     * one. A phone number already on a different person is refused, so one account can never
     * take over another person's contact details.
     *
     * @throws ValidationException 422 on {@code phoneNumber} when the phone belongs to someone else
     */
    public Person findOrCreateAccountHolder(final NewPerson input) {
        String email = TextValues.lowerCaseOrNull(input.getEmail());
        String phone = TextValues.trimOrNull(input.getPhoneNumber());
        Optional<Person> byEmail = findByEmail(email);
        requirePhoneFree(phone, byEmail.map(Person::getId).orElse(null));
        return byEmail.orElseGet(() -> personRepository.saveAndFlush(personMapper.toNewPerson(input, null, phone, email, null)));
    }

    /**
     * Changes a person's email and/or phone ({@code null} leaves a value unchanged), refusing a
     * value that already belongs to another person.
     */
    public void changeContact(final Person person, final String newEmail, final String newPhone) {
        String email = TextValues.lowerCaseOrNull(newEmail);
        String phone = TextValues.trimOrNull(newPhone);
        if (email != null) {
            findByEmail(email).filter(owner -> !owner.getId().equals(person.getId())).ifPresent(owner -> {
                throw ValidationException.duplicate("email", "Email belongs to another person.");
            });
            person.setEmail(email);
        }
        if (phone != null) {
            requirePhoneFree(phone, person.getId());
            person.setPhoneNumber(phone);
        }
    }

    private void requirePhoneFree(final String phone, final Long allowedOwnerId) {
        findByPhone(phone).filter(owner -> !Objects.equals(owner.getId(), allowedOwnerId)).ifPresent(owner -> {
            throw ValidationException.field("phoneNumber", "Phone number belongs to another person.");
        });
    }

    private Optional<Person> findByIdDocument(final String idType, final String idNumber, final String countryCode) {
        return idType == null || idNumber == null ? Optional.empty()
                : personRepository.findFirstByIdCountryCodeAndIdTypeAndIdNumberAndDeletedFalse(countryCode, idType, idNumber);
    }

    private Optional<Person> findByPhone(final String phone) {
        return phone == null ? Optional.empty() : personRepository.findFirstByPhoneNumberAndDeletedFalse(phone);
    }

    private Optional<Person> findByEmail(final String email) {
        return email == null ? Optional.empty() : personRepository.findFirstByEmailAndDeletedFalse(email);
    }
}
