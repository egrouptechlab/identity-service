package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.Stage;
import com.stride.identity.merchant.model.EffectiveStatus;

import com.stride.identity.merchant.model.FeatureState;
import com.stride.identity.merchant.dto.MerchantBoardResponse;
import com.stride.identity.merchant.dto.MerchantListFilter;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.merchant.model.MerchantProgress;
import com.stride.identity.merchant.model.MerchantRowCounts;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.organisation.OrganisationCount;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.merchant.repository.OrganisationDocumentCount;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.merchant.repository.OrganisationSpecifications;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.platform.reference.StatusCodes;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toMap;

/**
 * {@code GET /merchants} and {@code GET /merchants/board}: server-paged and server-filtered, with
 * a total per stage. Features and document counts are loaded once per page, not once per row.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MerchantListService {

    /** Sort fields a client may ask for, mapped to the entity property they sort on. */
    public static final String SORT_TRADING_NAME = "trading_name";
    public static final String SORT_CREATED_AT = "created_at";
    public static final String DEFAULT_SORT = SORT_CREATED_AT + ":desc";
    /** Stage isn't a column; sorting by it falls back to creation date until ONB-07/08 exist. */
    public static final String SORT_STAGE = "stage";
    private static final Map<String, String> SORT_PROPERTIES = Map.of(
            SORT_TRADING_NAME, "tradingName",
            SORT_CREATED_AT, "createdAt",
            SORT_STAGE, "createdAt");

    /** How many of the newest merchants each board column shows. */
    static final int BOARD_COLUMN_SIZE = 20;

    private final OrganisationRepository organisationRepository;
    private final OrganisationProductRepository organisationProductRepository;
    private final KycDocumentRepository kycDocumentRepository;
    private final MerchantMapper merchantMapper;
    private final OrganisationUserRepository organisationUserRepository;
    private final OrganisationPersonRepository organisationPersonRepository;
    private final AuditCreations auditCreations;
    private final AccountDirectory accountDirectory;

    public PagedResponse<MerchantRowResponse> list(final MerchantListFilter filter) {
        Specification<Organisation> filters = filterSpecification(filter);
        filter.validate();
        Specification<Organisation> filtersAndStage = filter.getStage() == null
                ? filters
                : filters.and(stageSpecification(Stage.fromQueryValue(filter.getStage())));

        Pageable pageable = filter.pageable(SORT_PROPERTIES, DEFAULT_SORT);
        Page<Organisation> page = organisationRepository.findAll(filtersAndStage, pageable);
        return PagedResponse.of(toRows(page.getContent()), filter.getPage(), filter.getPageSize(), page.getTotalElements(),
                totalsByStage(filters));
    }

    /** One column per stage, each with its total and its newest {@link #BOARD_COLUMN_SIZE} merchants. */
    public MerchantBoardResponse board(final String search, final String countryCode) {
        Specification<Organisation> filters = filterSpecification(MerchantListFilter.forBoard(search, countryCode));
        Map<String, Long> totals = totalsByStage(filters);
        Pageable newestFirst = PageRequest.of(0, BOARD_COLUMN_SIZE, Sort.by(SORT_PROPERTIES.get(SORT_CREATED_AT)).descending());
        List<MerchantBoardResponse.StageColumn> columns = java.util.Arrays.stream(Stage.values())
                .map(stage -> new MerchantBoardResponse.StageColumn(stage.name(), totals.get(stage.name()),
                        toRows(organisationRepository.findAll(filters.and(stageSpecification(stage)), newestFirst).getContent())))
                .toList();
        return new MerchantBoardResponse(columns);
    }

    public MerchantRowResponse rowFor(final Organisation organisation) {
        return toRows(List.of(organisation)).getFirst();
    }

    private List<MerchantRowResponse> toRows(final List<Organisation> organisations) {
        if (organisations.isEmpty()) {
            return List.of();
        }
        List<Long> organisationIds = organisations.stream().map(Organisation::getId).toList();
        Map<Long, List<OrganisationProduct>> productsByOrganisation = organisationProductRepository
                .findByOrganisationIdInAndDeletedFalse(organisationIds).stream()
                .collect(groupingBy(OrganisationProduct::getOrganisationId));
        Map<Long, Long> documentCounts = documentCounts(organisationIds);
        Map<Long, Long> awaitingReview = documentsAwaitingReview(organisationIds);
        Map<Long, Long> people = totals(organisationPersonRepository.countByOrganisationIdIn(organisationIds));
        Map<Long, Long> users = totals(organisationUserRepository.countByOrganisationIdIn(organisationIds));
        Map<Long, MerchantProfileResponse.Actor> creators = creators(organisationIds);
        return organisations.stream()
                .map(organisation -> {
                    long id = organisation.getId();
                    MerchantRowCounts counts = MerchantRowCounts.builder()
                            .documents(documentCounts.getOrDefault(id, 0L))
                            .documentsAwaitingReview(awaitingReview.getOrDefault(id, 0L))
                            .people(people.getOrDefault(id, 0L))
                            .users(users.getOrDefault(id, 0L))
                            .build();
                    return toRow(organisation, productsByOrganisation.getOrDefault(id, List.of()), counts, creators.get(id));
                })
                .toList();
    }

    /** Organisation id -> documents of the merchant itself plus those of its linked people. */
    private Map<Long, Long> documentCounts(final List<Long> organisationIds) {
        Map<Long, Long> counts = kycDocumentRepository.countByOrganisationIdIn(organisationIds).stream()
                .collect(toMap(OrganisationDocumentCount::getOrganisationId, OrganisationDocumentCount::getDocumentCount));
        kycDocumentRepository.countLinkedPersonDocumentsByOrganisationIdIn(organisationIds)
                .forEach(count -> counts.merge(count.getOrganisationId(), count.getDocumentCount(), Long::sum));
        return counts;
    }

    /** Organisation id -> documents, its own and its people's, still waiting for review. */
    private Map<Long, Long> documentsAwaitingReview(final List<Long> organisationIds) {
        Map<Long, Long> counts = new HashMap<>();
        kycDocumentRepository.countByOrganisationIdInAndStatus(organisationIds, StatusCodes.UPLOADED)
                .forEach(count -> counts.merge(count.getOrganisationId(), count.getDocumentCount(), Long::sum));
        kycDocumentRepository.countLinkedPersonDocumentsByOrganisationIdInAndStatus(organisationIds, StatusCodes.UPLOADED)
                .forEach(count -> counts.merge(count.getOrganisationId(), count.getDocumentCount(), Long::sum));
        return counts;
    }

    private static Map<Long, Long> totals(final List<OrganisationCount> counts) {
        return counts.stream().collect(toMap(OrganisationCount::getOrganisationId, OrganisationCount::getTotal, Long::sum));
    }

    /** Organisation id -> who captured it, from {@code MERCHANT_CREATED}, for the whole page at once. */
    private Map<Long, MerchantProfileResponse.Actor> creators(final List<Long> organisationIds) {
        Map<Long, AuditLog> created = auditCreations.firstByEntity(AuditEntityType.ORGANISATION, organisationIds, AuditAction.MERCHANT_CREATED);
        Map<Long, String> names = accountDirectory.fullNames(created.values().stream().map(AuditLog::getUserAccountId).toList());
        Map<Long, MerchantProfileResponse.Actor> creators = new HashMap<>();
        created.forEach((organisationId, row) -> creators.put(organisationId,
                MerchantProfileResponse.Actor.builder().id(row.getUserAccountId()).name(names.get(row.getUserAccountId()))
                        .at(row.getCreatedAt()).build()));
        return creators;
    }

    private MerchantRowResponse toRow(final Organisation organisation, final List<OrganisationProduct> products,
                                      final MerchantRowCounts counts, final MerchantProfileResponse.Actor createdBy) {
        return merchantMapper.toMerchantRowResponse(organisation, progress(organisation, products, counts), counts, createdBy);
    }

    private MerchantProgress progress(final Organisation organisation, final List<OrganisationProduct> products,
                                      final MerchantRowCounts counts) {
        OrganisationProduct kyb = MerchantProducts.findKyb(products).orElse(null);
        String kybStatus = kyb == null ? StatusCodes.PENDING : kyb.getStatus();
        long documentCount = counts.getDocuments();
        List<OrganisationProduct> features = MerchantProducts.features(products);
        // Whether a feature is synced and live in its own service isn't known here yet (ONB-07/08).
        List<FeatureState> featureStates = features.stream()
                .map(feature -> new FeatureState(MerchantProducts.featureOf(feature), feature.getStatus(), false, false))
                .toList();

        Stage stage = MerchantStatusCalculator.stage(kybStatus, (int) documentCount, featureStates);
        EffectiveStatus effectiveStatus = MerchantStatusCalculator.effectiveStatus(organisation.isDeleted(), organisation.getStatus(),
                kybStatus, featureStates);

        return MerchantProgress.builder()
                .kybStatus(kybStatus)
                .kybStatusDescription(kyb == null ? null : kyb.getStatusDescription())
                .stage(stage)
                .effectiveStatus(effectiveStatus)
                .features(features.stream().map(merchantMapper::toFeatureSummaryResponse).toList())
                .build();
    }

    /** Every filter except stage; a filter that wasn't sent adds nothing. */
    private static Specification<Organisation> filterSpecification(final MerchantListFilter filter) {
        Specification<Organisation> spec = OrganisationSpecifications.notDeleted();
        if (filter.getCountryCode() != null) {
            spec = spec.and(OrganisationSpecifications.countryCode(filter.getCountryCode()));
        }
        if (filter.searchPattern() != null) {
            spec = spec.and(OrganisationSpecifications.startsWith(filter.searchPattern()));
        }
        if (filter.getFrom() != null) {
            spec = spec.and(OrganisationSpecifications.createdFrom(filter.getFrom()));
        }
        if (filter.getTo() != null) {
            spec = spec.and(OrganisationSpecifications.createdBefore(filter.getTo()));
        }
        if (filter.getKybStatus() != null) {
            spec = spec.and(OrganisationSpecifications.kybStatus(filter.getKybStatus()));
        }
        if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
            spec = spec.and(OrganisationSpecifications.status(filter.getStatus().trim()));
        }
        if (filter.getFeature() != null) {
            spec = spec.and(OrganisationSpecifications.hasFeature(filter.getFeature()));
        }
        return spec;
    }

    private static Specification<Organisation> stageSpecification(final Stage stage) {
        return switch (stage) {
            case CAPTURED -> OrganisationSpecifications.stageCaptured();
            case KYB_IN_REVIEW -> OrganisationSpecifications.stageKybInReview();
            case CONFIGURING -> OrganisationSpecifications.stageConfiguring();
            case LIVE -> OrganisationSpecifications.stageLive();
        };
    }

    private Map<String, Long> totalsByStage(final Specification<Organisation> filters) {
        Map<String, Long> totals = new LinkedHashMap<>();
        for (Stage stage : Stage.values()) {
            totals.put(stage.name(), organisationRepository.count(filters.and(stageSpecification(stage))));
        }
        return totals;
    }

}
