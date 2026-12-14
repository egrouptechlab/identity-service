package com.stride.identity.platform.reference;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

/** Spring Data repository for supported countries. */
public interface CountryRepository extends JpaRepository<Country, Long> {
    Optional<Country> findByCountryCodeAndDeletedFalse(String countryCode);
    List<Country> findByDeletedFalseOrderByCountryCodeAsc();

    /** The country with its currency loaded, for use outside a transaction. */
    @EntityGraph(attributePaths = "currency")
    Optional<Country> findWithCurrencyByCountryCodeAndDeletedFalse(String countryCode);
}
