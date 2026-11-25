package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.AuditActor;
import com.stride.onboarding.merchant.dto.MerchantFeatureDto;
import com.stride.onboarding.merchant.dto.MerchantProfileDto;
import com.stride.onboarding.merchant.dto.MerchantRowDto;
import com.stride.onboarding.merchant.dto.SubjectActor;
import com.stride.onboarding.merchant.mapper.KybCheckMapper;
import com.stride.onboarding.merchant.mapper.KybDocumentMapper;
import com.stride.onboarding.merchant.mapper.MerchantAddressMapper;
import com.stride.onboarding.merchant.mapper.MerchantMapper;
import com.stride.onboarding.merchant.mapper.MerchantPersonMapper;
import com.stride.onboarding.merchant.model.KybCheckCodes;
import com.stride.onboarding.merchant.model.KycCheck;
import com.stride.onboarding.merchant.model.KycDocument;
import com.stride.onboarding.merchant.model.MerchantCodes;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.model.OrganisationPerson;
import com.stride.onboarding.merchant.model.OrganisationProduct;
import com.stride.onboarding.merchant.repository.MerchantAuditReader;
import com.stride.onboarding.merchant.repository.OrganisationAddressRepository;
import com.stride.onboarding.merchant.repository.OrganisationProductRepository;
import com.stride.onboarding.shared.audit.AuditAction;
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
    private final MerchantPersonMapper personMapper;
    private final KybDocumentMapper documentMapper;
    private final KybCheckMapper checkMapper;

    /** Who did what, read once from the audit log for the whole profile. */
    private record Actors(MerchantProfileDto.Actor createdBy, MerchantProfileDto.Actor kybDecidedBy,
                          Map<Long, String> uploadedBy, Map<Long, String> reviewedBy, Map<Long, String> checkedBy) {
    }

    @Transactional(readOnly = true)
    public MerchantProfileDto get(final long merchantId) {
        Organisation merchant = merchantLookup.require(merchantId);
        List<OrganisationProduct> products = organisationProductRepository.findActiveByOrganisationIdIn(List.of(merchantId));
        KybRecords records = kybRecordLoader.load(merchantId);
        Actors actors = readActors(merchantId);
        Map<Long, String> personNames = personNames(records.personLinks());
        Map<Long, KycDocument> documentsById = records.documents().stream()
                .collect(Collectors.toMap(KycDocument::getId, Function.identity()));

        return MerchantProfileDto.builder()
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
                        .map(addressMapper::toAddressDto).toList())
                .people(records.personLinks().stream().map(personMapper::toPersonLinkDto).toList())
                .documents(records.documents().stream()
                        .map(document -> toDocument(document, merchant, personNames, actors)).toList())
                .checks(records.checks().stream()
                        .map(check -> toCheck(check, merchant, personNames, documentsById, actors)).toList())
                .build();
    }

    /** The list row, with each feature's status description added. */
    private MerchantRowDto summary(final Organisation merchant, final List<OrganisationProduct> products) {
        List<MerchantFeatureDto> features = products.stream()
                .filter(MerchantProducts::isFeature)
                .map(merchantMapper::toFeatureDetailDto)
                .toList();
        return listService.rowFor(merchant).toBuilder().features(features).build();
    }

    private static String kybStatusDescription(final List<OrganisationProduct> products) {
        return MerchantProducts.findKyb(products).map(OrganisationProduct::getStatusDescription).orElse(null);
    }

    private Actors readActors(final long merchantId) {
        List<AuditActor> merchantEvents = auditReader.profileActors(merchantId);
        List<SubjectActor> subjectEvents = auditReader.subjectActors(merchantId);
        MerchantProfileDto.Actor createdBy = merchantEvents.stream()
                .filter(event -> AuditAction.MERCHANT_CREATED.name().equals(event.action()))
                .map(AuditActor::actor)
                .findFirst().orElse(null);
        MerchantProfileDto.Actor latestKybDecision = merchantEvents.stream()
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



    private MerchantProfileDto.Document toDocument(final KycDocument document, final Organisation merchant,
                                                   final Map<Long, String> personNames, final Actors actors) {
        String ownerName = document.getOrganisationId() == null ? personNames.get(document.getPersonId()) : merchant.getTradingName();
        return documentMapper.toDocumentDto(document, ownerName,
                actors.uploadedBy().get(document.getId()), actors.reviewedBy().get(document.getId()));
    }

    private MerchantProfileDto.Check toCheck(final KycCheck check, final Organisation merchant, final Map<Long, String> personNames,
                                             final Map<Long, KycDocument> documentsById, final Actors actors) {
        String subjectName = switch (check.subjectType()) {
            case MerchantCodes.ORGANISATION -> merchant.getTradingName();
            case MerchantCodes.PERSON -> personNames.get(check.subjectId());
            default -> documentsById.containsKey(check.subjectId()) ? documentsById.get(check.subjectId()).getDocumentType() : null;
        };
        // Only a manual check was done by a person; a provider check has no "checked by".
        String checkedBy = KybCheckCodes.MANUAL.equals(check.getProvider()) ? actors.checkedBy().get(check.getId()) : null;
        return checkMapper.toCheckDto(check, subjectName, checkedBy);
    }
}
