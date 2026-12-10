package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.AuditActor;
import com.stride.identity.merchant.dto.MerchantFeatureResponse;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.merchant.model.SubjectActor;
import com.stride.identity.merchant.mapper.KybCheckMapper;
import com.stride.identity.merchant.mapper.KybDocumentMapper;
import com.stride.identity.merchant.mapper.MerchantAddressMapper;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.merchant.mapper.MerchantPersonMapper;
import com.stride.identity.platform.person.PersonMapper;
import com.stride.identity.merchant.model.KybCheckCodes;
import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.platform.organisation.OrganisationAddressRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.audit.AuditAction;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code GET /merchants/{id}}: the full merchant profile. Every write route returns this too, so
 * the portal always shows the state it just changed. Names of the people who captured, uploaded,
 * reviewed, checked or decided are read from the audit log.
 */
@Service
@RequiredArgsConstructor
public class MerchantProfileService {

    private static final Set<String> KYB_DECISIONS = Set.of(AuditAction.KYB_APPROVED.name(), AuditAction.KYB_REJECTED.name());

    private final MerchantLookup merchantLookup;
    private final OrganisationProductRepository organisationProductRepository;
    private final OrganisationAddressRepository addressRepository;
    private final KybRecordLoader kybRecordLoader;
    private final MerchantAuditReader auditReader;
    private final MerchantListService listService;
    private final MerchantMapper merchantMapper;
    private final MerchantAddressMapper addressMapper;
    private final MerchantPersonMapper merchantPersonMapper;
    private final PersonMapper personMapper;
    private final KybDocumentMapper documentMapper;
    private final KybCheckMapper checkMapper;

    /** Who did what, read once from the audit log for the whole profile. */
    private record Actors(MerchantProfileResponse.Actor createdBy, MerchantProfileResponse.Actor kybDecidedBy,
                          Map<Long, String> uploadedBy, Map<Long, String> reviewedBy, Map<Long, String> checkedBy) {
    }

    @Transactional(readOnly = true)
    public MerchantProfileResponse get(final long merchantId) {
        Organisation merchant = merchantLookup.require(merchantId);
        List<OrganisationProduct> products = organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(merchantId));
        KybRecords records = kybRecordLoader.load(merchantId);
        Actors actors = readActors(merchantId);
        Map<Long, String> personNames = personNames(records.personLinks());
        Map<Long, KycDocument> documentsById = records.documents().stream()
                .collect(Collectors.toMap(KycDocument::getId, Function.identity()));

        return MerchantProfileResponse.builder()
                .summary(summary(merchant, products))
                .organisationType(merchant.getOrganisationType())
                .taxNumber(merchant.getTaxNumber())
                .email(merchant.getEmail())
                .phoneNumber(merchant.getPhoneNumber())
                .website(merchant.getWebsite())
                .statusDescription(merchant.getStatusDescription())
                .kybStatusDescription(kybStatusDescription(products))
                .kybDecidedBy(actors.kybDecidedBy())
                .createdBy(actors.createdBy())
                .addresses(addressRepository.findByOrganisationIdAndDeletedFalseOrderByIdAsc(merchantId).stream()
                        .map(addressMapper::toAddressResponse).toList())
                .people(records.personLinks().stream().map(merchantPersonMapper::toPersonLinkResponse).toList())
                .documents(records.documents().stream()
                        .map(document -> toDocument(document, merchant, personNames, actors)).toList())
                .checks(records.checks().stream()
                        .map(check -> toCheck(check, merchant, personNames, documentsById, actors)).toList())
                .build();
    }

    /** The list row, with each feature's status description added. */
    private MerchantRowResponse summary(final Organisation merchant, final List<OrganisationProduct> products) {
        List<MerchantFeatureResponse> features = products.stream()
                .filter(MerchantProducts::isFeature)
                .map(merchantMapper::toFeatureDetailResponse)
                .toList();
        return listService.rowFor(merchant).toBuilder().features(features).build();
    }

    private static String kybStatusDescription(final List<OrganisationProduct> products) {
        return MerchantProducts.findKyb(products).map(OrganisationProduct::getStatusDescription).orElse(null);
    }

    private Actors readActors(final long merchantId) {
        List<AuditActor> merchantEvents = auditReader.profileActors(merchantId);
        List<SubjectActor> subjectEvents = auditReader.subjectActors(merchantId);
        MerchantProfileResponse.Actor createdBy = merchantEvents.stream()
                .filter(event -> AuditAction.MERCHANT_CREATED.name().equals(event.action()))
                .map(AuditActor::actor)
                .findFirst().orElse(null);
        MerchantProfileResponse.Actor latestKybDecision = merchantEvents.stream()
                .filter(event -> KYB_DECISIONS.contains(event.action()))
                .map(AuditActor::actor)
                .reduce((earlier, later) -> later).orElse(null);
        return new Actors(createdBy, latestKybDecision,
                namesBySubject(subjectEvents, AuditAction.DOCUMENT_UPLOADED),
                namesBySubject(subjectEvents, AuditAction.DOCUMENT_REVIEWED),
                namesBySubject(subjectEvents, AuditAction.CHECK_RECORDED));
    }

    /** Subject id -> name of whoever last did {@code action} to it. */
    private static Map<Long, String> namesBySubject(final List<SubjectActor> events, final AuditAction action) {
        return events.stream()
                .filter(event -> action.name().equals(event.action()) && event.subjectId() != null && event.name() != null)
                .collect(Collectors.toMap(SubjectActor::subjectId, SubjectActor::name, (earlier, later) -> later));
    }

    private Map<Long, String> personNames(final List<OrganisationPerson> personLinks) {
        return personLinks.stream().collect(Collectors.toMap(link -> link.getPerson().getId(),
                link -> personMapper.toFullName(link.getPerson()), (first, second) -> first));
    }



    private MerchantProfileResponse.Document toDocument(final KycDocument document, final Organisation merchant,
                                                   final Map<Long, String> personNames, final Actors actors) {
        String ownerName = document.getOrganisationId() == null ? personNames.get(document.getPersonId()) : merchant.getTradingName();
        return documentMapper.toDocumentResponse(document, ownerName,
                actors.uploadedBy().get(document.getId()), actors.reviewedBy().get(document.getId()));
    }

    private MerchantProfileResponse.Check toCheck(final KycCheck check, final Organisation merchant, final Map<Long, String> personNames,
                                             final Map<Long, KycDocument> documentsById, final Actors actors) {
        String subjectName = switch (check.subjectType()) {
            case ORGANISATION -> merchant.getTradingName();
            case PERSON -> personNames.get(check.subjectId());
            case DOCUMENT -> documentsById.containsKey(check.subjectId()) ? documentsById.get(check.subjectId()).getDocumentType() : null;
        };
        // Only a manual check was done by a person; a provider check has no "checked by".
        String checkedBy = KybCheckCodes.MANUAL.equals(check.getProvider()) ? actors.checkedBy().get(check.getId()) : null;
        return checkMapper.toCheckResponse(check, subjectName, checkedBy);
    }
}
