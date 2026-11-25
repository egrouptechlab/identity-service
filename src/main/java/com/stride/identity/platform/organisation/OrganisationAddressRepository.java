package com.stride.identity.platform.organisation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrganisationAddressRepository extends JpaRepository<OrganisationAddress, Long> {
    List<OrganisationAddress> findByOrganisationIdAndDeletedFalseOrderByIdAsc(Long organisationId);
}
