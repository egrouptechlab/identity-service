package com.stride.onboarding.merchant.repository;

import com.stride.onboarding.merchant.model.OrganisationProduct;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

public interface OrganisationProductRepository extends JpaRepository<OrganisationProduct, Long> {

    /** Every live KYB/feature row for this page's merchants, one query instead of one per row. */
    @Query("select op from OrganisationProduct op join fetch op.product where op.organisationId in :organisationIds and op.deleted = false")
    List<OrganisationProduct> findActiveByOrganisationIdIn(List<Long> organisationIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select op from OrganisationProduct op join fetch op.product p where op.organisationId = :organisationId and p.code = 'psp' and op.productRole = 'MERCHANT' and op.deleted = false")
    Optional<OrganisationProduct> lockKyb(Long organisationId);

}
