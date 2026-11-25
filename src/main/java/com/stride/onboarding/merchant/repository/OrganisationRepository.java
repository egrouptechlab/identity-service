package com.stride.onboarding.merchant.repository;

import com.stride.onboarding.merchant.model.Organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface OrganisationRepository extends JpaRepository<Organisation, Long>, JpaSpecificationExecutor<Organisation> {
    Optional<Organisation> findByIdAndDeletedFalse(Long id);
    Optional<Organisation> findFirstByCountry_IdAndRegistrationNumberAndDeletedFalse(Long countryId, String registrationNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Organisation o where o.id = :id and o.deleted = false")
    Optional<Organisation> lockActiveById(Long id);
}
