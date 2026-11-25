package com.stride.identity.platform.reference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CountryRepository extends JpaRepository<Country, Long> {
    Optional<Country> findByCountryCodeAndDeletedFalse(String countryCode);
}
