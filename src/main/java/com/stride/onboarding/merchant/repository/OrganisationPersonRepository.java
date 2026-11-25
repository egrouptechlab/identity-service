package com.stride.onboarding.merchant.repository;
import com.stride.onboarding.merchant.model.OrganisationPerson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface OrganisationPersonRepository extends JpaRepository<OrganisationPerson, Long> {
    boolean existsByOrganisationIdAndPerson_IdAndDeletedFalse(Long organisationId, Long personId);
    @Query("select op from OrganisationPerson op join fetch op.person p where op.organisationId = :organisationId and op.deleted = false and p.deleted = false order by op.id")
    List<OrganisationPerson> findActiveForMerchant(Long organisationId);
    Optional<OrganisationPerson> findByIdAndOrganisationIdAndDeletedFalse(Long id, Long organisationId);
}
