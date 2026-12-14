package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.MerchantProfileActors;
import com.stride.identity.merchant.dto.MerchantFeatureResponse;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.merchant.mapper.KybCheckMapper;
import com.stride.identity.merchant.mapper.KybDocumentMapper;
import com.stride.identity.merchant.mapper.MerchantAddressMapper;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.merchant.mapper.MerchantPersonMapper;
import com.stride.identity.merchant.model.KybCheckCodes;
import com.stride.identity.merchant.model.KycCheck;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.merchant.model.MerchantCodes;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationPerson;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.platform.organisation.OrganisationAddressRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import java.util.List;
import java.util.Map;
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

    private final MerchantLookup merchantLookup;
    private final OrganisationProductRepository organisationProductRepository;
    private final OrganisationAddressRepository addressRepository;
    private final KybRecordLoader kybRecordLoader;
    private final MerchantAuditReader auditReader;
    private final MerchantListService listService;
    private final MerchantMapper merchantMapper;
    private final MerchantAddressMapper addressMapper;
    private final MerchantPersonMapper merchantPersonMapper;
    private final KybDocumentMapper documentMapper;
    private final KybCheckMapper checkMapper;

    @Transactional(readOnly = true)
    public MerchantProfileResponse get(final long merchantId) {
        Organisation merchant = merchantLookup.require(merchantId);
        List<OrganisationProduct> products = organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(merchantId));
        KybRecords records = kybRecordLoader.load(merchantId);
        MerchantProfileActors actors = auditReader.profileActors(merchantId);
        Map<Long, String> personNames = personNames(records.personLinks());
        Map<Long, KycDocument> documentsById = records.documents().stream()
                .collect(Collectors.toMap(KycDocument::getId, Function.identity()));

        return MerchantProfileResponse.builder()
                .summary(summary(merchant, products, actors.getCreatedBy()))
                .taxNumber(merchant.getTaxNumber())
                .website(merchant.getWebsite())
                .kybDecidedBy(actors.getKybDecidedBy())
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
    private MerchantRowResponse summary(final Organisation merchant, final List<OrganisationProduct> products,
                                        final MerchantProfileResponse.Actor createdBy) {
        List<MerchantFeatureResponse> features = products.stream()
                .filter(MerchantProducts::isFeature)
                .map(merchantMapper::toFeatureDetailResponse)
                .toList();
        return listService.rowFor(merchant).toBuilder().features(features).createdBy(createdBy).build();
    }

    private Map<Long, String> personNames(final List<OrganisationPerson> personLinks) {
        return personLinks.stream().collect(Collectors.toMap(link -> link.getPerson().getId(),
                link -> link.getPerson().fullName(), (first, second) -> first));
    }

    private MerchantProfileResponse.Document toDocument(final KycDocument document, final Organisation merchant,
                                                   final Map<Long, String> personNames, final MerchantProfileActors actors) {
        String ownerName = document.getOrganisationId() == null ? personNames.get(document.getPersonId()) : merchant.getTradingName();
        return documentMapper.toDocumentResponse(document, ownerName,
                actors.getUploadedBy().get(document.getId()), actors.getReviewedBy().get(document.getId()));
    }

    private MerchantProfileResponse.Check toCheck(final KycCheck check, final Organisation merchant, final Map<Long, String> personNames,
                                             final Map<Long, KycDocument> documentsById, final MerchantProfileActors actors) {
        String subjectName = switch (check.subjectType()) {
            case ORGANISATION -> merchant.getTradingName();
            case PERSON -> personNames.get(check.subjectId());
            case DOCUMENT -> documentsById.containsKey(check.subjectId()) ? documentsById.get(check.subjectId()).getDocumentType() : null;
        };
        // Only a manual check was done by a person; a provider check has no "checked by".
        String checkedBy = KybCheckCodes.MANUAL.equals(check.getProvider()) ? actors.getCheckedBy().get(check.getId()) : null;
        return checkMapper.toCheckResponse(check, subjectName, checkedBy);
    }
}
