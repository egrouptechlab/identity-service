package com.stride.identity.merchant.repository;

import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.reference.DocumentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

/** Loads and persists KYB and identity documents. */
public interface KycDocumentRepository extends JpaRepository<KycDocument, Long> {
    Optional<KycDocument> findByIdAndDeletedFalse(Long id);

    /** Includes deleted documents: a file URL is unique across every row. */
    boolean existsByFileUrl(String fileUrl);

    @Query("""
            select kd from KycDocument kd where kd.deleted = false and
            (kd.organisationId = :organisationId or kd.personId in :personIds)
            order by kd.createdAt desc, kd.id desc
            """)
    List<KycDocument> findForMerchant(Long organisationId, List<Long> personIds);

    @Query("""
            select kd.organisationId as organisationId, count(kd) as documentCount
            from KycDocument kd
            where kd.organisationId in :organisationIds and kd.deleted = false
            group by kd.organisationId
            """)
    List<OrganisationDocumentCount> countByOrganisationIdIn(List<Long> organisationIds);

    @Query("""
            select op.organisationId as organisationId, count(distinct kd.id) as documentCount
            from OrganisationPerson op, KycDocument kd
            where op.organisationId in :organisationIds and op.deleted = false and op.person.deleted = false
              and kd.personId = op.person.id and kd.deleted = false
            group by op.organisationId
            """)
    List<OrganisationDocumentCount> countLinkedPersonDocumentsByOrganisationIdIn(List<Long> organisationIds);

    @Query("""
            select kd.organisationId as organisationId, count(kd) as documentCount
            from KycDocument kd
            where kd.organisationId in :organisationIds and kd.status = :status and kd.deleted = false
            group by kd.organisationId
            """)
    List<OrganisationDocumentCount> countByOrganisationIdInAndStatus(List<Long> organisationIds, DocumentStatus status);

    @Query("""
            select op.organisationId as organisationId, count(distinct kd.id) as documentCount
            from OrganisationPerson op, KycDocument kd
            where op.organisationId in :organisationIds and op.deleted = false and op.person.deleted = false
              and kd.personId = op.person.id and kd.status = :status and kd.deleted = false
            group by op.organisationId
            """)
    List<OrganisationDocumentCount> countLinkedPersonDocumentsByOrganisationIdInAndStatus(List<Long> organisationIds, DocumentStatus status);
}
