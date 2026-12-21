package com.stride.identity.platform.person;

import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.TextNormaliser;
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
    public Person findOrCreate(NewPerson input, String countryCode) {
        String idNumber = TextNormaliser.normaliseIdNumber(input.getIdNumber());
        String phone = TextNormaliser.trimOrNull(input.getPhoneNumber());
        String email = TextNormaliser.lowerCaseOrNull(input.getEmail());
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
    public Person findOrCreateAccountHolder(NewPerson input) {
        String email = TextNormaliser.lowerCaseOrNull(input.getEmail());
        String phone = TextNormaliser.trimOrNull(input.getPhoneNumber());
        Optional<Person> byEmail = findByEmail(email);
        requirePhoneFree(phone, byEmail.map(Person::getId).orElse(null));
        return byEmail.orElseGet(() -> personRepository.saveAndFlush(personMapper.toNewPerson(input, null, phone, email, null)));
    }

    /**
     * A person registering themselves: always a new row. Someone whose email, phone number or ID
     * document is already on file is refused, so an unverified caller can never claim that person.
     *
     * @param countryCode the country the ID document was issued in
     * @throws ValidationException 422 on the field that is already registered
     */
    public Person createSelfRegistered(NewPerson input, String countryCode) {
        String email = TextNormaliser.lowerCaseOrNull(input.getEmail());
        String phone = TextNormaliser.trimOrNull(input.getPhoneNumber());
        String idNumber = TextNormaliser.normaliseIdNumber(input.getIdNumber());
        if (findByEmail(email).isPresent()) {
            throw ValidationException.duplicate("email", "Email is already registered.");
        }
        if (findByPhone(phone).isPresent()) {
            throw ValidationException.duplicate("phoneNumber", "Phone number is already registered.");
        }
        if (findByIdDocument(input.getIdType(), idNumber, countryCode).isPresent()) {
            throw ValidationException.duplicate("idNumber", "ID number is already registered.");
        }
        return personRepository.saveAndFlush(personMapper.toNewPerson(input, idNumber, phone, email, countryCode));
    }

    /**
     * Changes a person's email and/or phone ({@code null} leaves a value unchanged), refusing a
     * value that already belongs to another person.
     */
    public void changeContact(Person person, String newEmail, String newPhone) {
        String email = TextNormaliser.lowerCaseOrNull(newEmail);
        String phone = TextNormaliser.trimOrNull(newPhone);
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

    private void requirePhoneFree(String phone, Long allowedOwnerId) {
        findByPhone(phone).filter(owner -> !Objects.equals(owner.getId(), allowedOwnerId)).ifPresent(owner -> {
            throw ValidationException.field("phoneNumber", "Phone number belongs to another person.");
        });
    }

    private Optional<Person> findByIdDocument(String idType, String idNumber, String countryCode) {
        return idType == null || idNumber == null
                ? Optional.empty()
                : personRepository.findFirstByIdCountryCodeAndIdTypeAndIdNumberAndDeletedFalse(countryCode, idType, idNumber);
    }

    private Optional<Person> findByPhone(String phone) {
        return phone == null ? Optional.empty() : personRepository.findFirstByPhoneNumberAndDeletedFalse(phone);
    }

    private Optional<Person> findByEmail(String email) {
        return email == null ? Optional.empty() : personRepository.findFirstByEmailAndDeletedFalse(email);
    }
}
