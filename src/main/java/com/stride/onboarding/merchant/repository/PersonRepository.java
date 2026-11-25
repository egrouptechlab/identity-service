package com.stride.onboarding.merchant.repository;
import com.stride.onboarding.merchant.model.Person;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PersonRepository extends JpaRepository<Person, Long> {
    Optional<Person> findByIdAndDeletedFalse(Long id);
    Optional<Person> findFirstByIdCountryCodeAndIdTypeAndIdNumberAndDeletedFalse(String idCountryCode, String idType, String idNumber);
    Optional<Person> findFirstByPhoneNumberAndDeletedFalse(String phoneNumber);
    Optional<Person> findFirstByEmailAndDeletedFalse(String email);
}
