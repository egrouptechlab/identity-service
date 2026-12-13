package com.stride.identity.platform.person;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

/** Spring Data repository for identity persons. */
public interface PersonRepository extends JpaRepository<Person, Long> {
    Optional<Person> findByIdAndDeletedFalse(Long id);
    Optional<Person> findFirstByIdCountryCodeAndIdTypeAndIdNumberAndDeletedFalse(String idCountryCode, String idType, String idNumber);
    Optional<Person> findFirstByPhoneNumberAndDeletedFalse(String phoneNumber);
    Optional<Person> findFirstByEmailAndDeletedFalse(String email);
}
