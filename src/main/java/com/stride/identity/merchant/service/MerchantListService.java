package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.Stage;
import com.stride.identity.merchant.model.EffectiveStatus;

import com.stride.identity.merchant.model.FeatureState;
import com.stride.identity.merchant.dto.MerchantBoardResponse;
import com.stride.identity.merchant.dto.MerchantFeatureResponse;
import com.stride.identity.merchant.dto.MerchantListFilter;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.merchant.mapper.MerchantMapper;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.merchant.repository.OrganisationDocumentCount;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.merchant.repository.OrganisationSpecifications;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.StatusCodes;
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

    public PagedResponse<MerchantRowResponse> list(final MerchantListFilter filter) {
        Specification<Organisation> filters = filterSpecification(filter);
        Specification<Organisation> filtersAndStage = filter.stage() == null
                ? filters
                : filters.and(stageSpecification(Stage.fromQueryValue(filter.stage())));

        Pageable pageable = PageRequest.of(filter.page() - 1, filter.pageSize(), sortFor(filter));
        Page<Organisation> page = organisationRepository.findAll(filtersAndStage, pageable);
        return PagedResponse.of(toRows(page.getContent()), filter.page(), filter.pageSize(), page.getTotalElements(),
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
        return organisations.stream()
                .map(organisation -> toRow(organisation,
                        productsByOrganisation.getOrDefault(organisation.getId(), List.of()),
                        documentCounts.getOrDefault(organisation.getId(), 0L)))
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

    private MerchantRowResponse toRow(final Organisation organisation, final List<OrganisationProduct> products, final long documentCount) {
        String kybStatus = MerchantProducts.findKyb(products).map(OrganisationProduct::getStatus).orElse(StatusCodes.PENDING);
        List<OrganisationProduct> features = MerchantProducts.features(products);
        // Whether a feature is synced and live in its own service isn't known here yet (ONB-07/08).
        List<FeatureState> featureStates = features.stream()
                .map(feature -> new FeatureState(MerchantProducts.featureOf(feature), feature.getStatus(), false, false))
                .toList();

        Stage stage = MerchantStatusCalculator.stage(kybStatus, (int) documentCount, featureStates);
        EffectiveStatus effectiveStatus = MerchantStatusCalculator.effectiveStatus(organisation.isDeleted(), organisation.getStatus(),
                kybStatus, featureStates);

        List<MerchantFeatureResponse> featureResponses = features.stream().map(merchantMapper::toFeatureSummaryResponse).toList();
        return merchantMapper.toMerchantRowResponse(organisation, kybStatus, stage.name(), effectiveStatus.name(), featureResponses, documentCount);
    }

    /** Every filter except stage; a filter that wasn't sent adds nothing. */
    private static Specification<Organisation> filterSpecification(final MerchantListFilter filter) {
        Specification<Organisation> spec = OrganisationSpecifications.notDeleted();
        if (filter.countryCode() != null) {
            spec = spec.and(OrganisationSpecifications.countryCode(filter.countryCode()));
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            spec = spec.and(OrganisationSpecifications.search(filter.search()));
        }
        if (filter.from() != null) {
            spec = spec.and(OrganisationSpecifications.createdFrom(filter.from()));
        }
        if (filter.to() != null) {
            spec = spec.and(OrganisationSpecifications.createdBefore(filter.to()));
        }
        if (filter.kybStatus() != null) {
            spec = spec.and(OrganisationSpecifications.kybStatus(filter.kybStatus()));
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

    private static Sort sortFor(final MerchantListFilter filter) {
        String property = SORT_PROPERTIES.get(filter.sortField());
        if (property == null) {
            throw ValidationException.field("sort", "Use " + SORT_TRADING_NAME + ", " + SORT_STAGE + " or " + SORT_CREATED_AT + ".");
        }
        return filter.sortDescending() ? Sort.by(property).descending() : Sort.by(property).ascending();
    }
}
