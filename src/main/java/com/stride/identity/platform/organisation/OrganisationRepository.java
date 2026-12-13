package com.stride.identity.platform.organisation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.Optional;

/** Loads and persists merchant organisations. */
public interface OrganisationRepository extends JpaRepository<Organisation, Long>, JpaSpecificationExecutor<Organisation> {
    Optional<Organisation> findByIdAndDeletedFalse(Long id);
    Optional<Organisation> findFirstByCountry_IdAndRegistrationNumberAndDeletedFalse(Long countryId, String registrationNumber);

}
