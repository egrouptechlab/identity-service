package com.stride.identity.platform.organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/** Loads and persists organisation addresses. */
public interface OrganisationAddressRepository extends JpaRepository<OrganisationAddress, Long> {
    List<OrganisationAddress> findByOrganisationIdAndDeletedFalseOrderByIdAsc(Long organisationId);
}
