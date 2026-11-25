package com.stride.onboarding.merchant.repository;
import com.stride.onboarding.shared.model.Country;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CountryRepository extends JpaRepository<Country, Long> {
    Optional<Country> findByCountryCodeAndDeletedFalse(String countryCode);
}
