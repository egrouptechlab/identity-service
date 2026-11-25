package com.stride.onboarding.merchant.repository;
import com.stride.onboarding.merchant.model.OrganisationAddress;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrganisationAddressRepository extends JpaRepository<OrganisationAddress, Long> {
    List<OrganisationAddress> findByOrganisationIdAndDeletedFalseOrderByIdAsc(Long organisationId);
}
