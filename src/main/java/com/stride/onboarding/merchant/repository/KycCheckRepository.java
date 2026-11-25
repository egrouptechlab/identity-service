package com.stride.onboarding.merchant.repository;
import com.stride.onboarding.merchant.model.KycCheck;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface KycCheckRepository extends JpaRepository<KycCheck, Long> {
    @Query("""
            select kc from KycCheck kc where kc.deleted = false and
            (kc.organisationId = :organisationId or kc.personId in :personIds or kc.kycDocumentId in :documentIds)
            order by kc.createdAt desc, kc.id desc
            """)
    List<KycCheck> findForMerchant(Long organisationId, List<Long> personIds, List<Long> documentIds);
}
