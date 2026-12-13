package com.stride.identity.merchant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stride.identity.merchant.model.MerchantFeature;

import com.stride.identity.merchant.model.Stage;
import com.stride.identity.merchant.model.EffectiveStatus;

import com.stride.identity.merchant.dto.MerchantListFilter;
import com.stride.identity.merchant.dto.MerchantBoardResponse;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.dto.MerchantRowResponse;
import com.stride.identity.platform.account.AccountDirectory;
import com.stride.identity.platform.audit.AuditAction;
import com.stride.identity.platform.audit.AuditCreations;
import com.stride.identity.platform.audit.AuditEntityType;
import com.stride.identity.platform.audit.AuditLog;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationCount;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.merchant.repository.OrganisationDocumentCount;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.shared.dto.PagedResponse;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.reference.Country;
import com.stride.identity.platform.reference.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MerchantListService: GET /merchants -- paging, row assembly, totals by stage")
class MerchantListServiceTest {

    @Test
    @DisplayName("merchant summary uses camelCase JSON fields")
    void merchantSummaryKeepsItsJsonFieldNames() {
        MerchantRowResponse row = MerchantRowResponse.builder()
                .id(1L)
                .merchantCode("MRC001")
                .effectiveStatus(EffectiveStatus.ACTIVE.name())
                .documentCount(2)
                .build();

        ObjectMapper mapper = new ObjectMapper();
        var json = mapper.valueToTree(row);

        assertThat(json.get("merchantCode").asText()).isEqualTo("MRC001");
        assertThat(json.get("effectiveStatus").asText()).isEqualTo("ACTIVE");
        assertThat(json.get("documentCount").asLong()).isEqualTo(2);
        assertThat(json.has("merchant_code")).isFalse();

        var profile = mapper.valueToTree(MerchantProfileResponse.builder().summary(row).build());
        assertThat(profile.get("merchantCode").asText()).isEqualTo("MRC001");
    }

    @Mock
    private OrganisationRepository organisationRepository;
    @Mock
    private OrganisationProductRepository organisationProductRepository;
    @Mock
    private KycDocumentRepository kycDocumentRepository;
    @Mock
    private OrganisationUserRepository organisationUserRepository;
    @Mock
    private OrganisationPersonRepository organisationPersonRepository;
    @Mock
    private AuditCreations auditCreations;
    @Mock
    private AccountDirectory accountDirectory;

    private MerchantListService service;

    @BeforeEach
    void setUp() {
        service = new MerchantListService(organisationRepository, organisationProductRepository, kycDocumentRepository,
                new com.stride.identity.merchant.mapper.MerchantMapper(), organisationUserRepository, organisationPersonRepository,
                auditCreations, accountDirectory);
        lenient().when(organisationRepository.count(ArgumentMatchers.<Specification<Organisation>>any())).thenReturn(0L);
    }

    private static MerchantListFilter filter(final String sortField, final boolean descending) {
        return MerchantListFilter.builder().page(1).pageSize(25)
                .sort(sortField + (descending ? ":desc" : ":asc")).build();
    }

    private static Organisation organisation(final long id) throws Exception {
        Organisation organisation = new Organisation();
        set(organisation, "id", id);
        organisation.setLegalName("Acme Traders Limited");
        organisation.setTradingName("Acme Traders");
        organisation.setRegistrationNumber("PVT-2019-001234");
        organisation.setStatus("ACTIVE");
        organisation.setDeleted(false);
        organisation.setCreatedAt(Instant.parse("2026-03-10T09:00:00Z"));
        organisation.setUpdatedAt(Instant.parse("2026-03-12T09:00:00Z"));
        Country country = new Country();
        set(country, "countryCode", "KE");
        organisation.setCountry(country);
        return organisation;
    }

    private static OrganisationProduct organisationProduct(final long organisationId, final String productCode, final String productRole,
                                                             final String status) throws Exception {
        OrganisationProduct op = new OrganisationProduct();
        op.setOrganisationId(organisationId);
        op.setProductRole(productRole);
        op.setStatus(status);
        Product product = new Product();
        set(product, "code", productCode);
        op.setProduct(product);
        return op;
    }

    private static void set(final Object target, final String field, final Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    @DisplayName("a row's kyb_status, stage and effective_status come from its KYB row, features and document count; features use the API name, and other products are not features")
    void assemblesOneRowFromItsBatchedData() throws Exception {
        Organisation organisation = organisation(1L);
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(organisation), PageRequest.of(0, 25), 1));
        when(organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(1L)))
                .thenReturn(List.of(organisationProduct(1L, "psp", "MERCHANT", "ACTIVE"), organisationProduct(1L, "PSP_COLLECTION", null, "ACTIVE"),
                        organisationProduct(1L, "lms", "LEGACY", "ACTIVE")));
        when(kycDocumentRepository.countByOrganisationIdIn(List.of(1L))).thenReturn(List.of(documentCount(1L, 3)));
        when(kycDocumentRepository.countLinkedPersonDocumentsByOrganisationIdIn(List.of(1L))).thenReturn(List.of(documentCount(1L, 2)));

        PagedResponse<MerchantRowResponse> result = service.list(filter("created_at", true));

        assertThat(result.items()).hasSize(1);
        MerchantRowResponse row = result.items().get(0);
        assertThat(row.getId()).isEqualTo(1L);
        assertThat(row.getCountryCode()).isEqualTo("KE");
        assertThat(row.getKybStatus()).isEqualTo("ACTIVE");
        assertThat(row.getStage()).isEqualTo(Stage.CONFIGURING.name());
        assertThat(row.getEffectiveStatus()).isEqualTo(EffectiveStatus.ACTIVE.name());
        assertThat(row.getDocumentCount()).isEqualTo(5);
        assertThat(row.getFeatures()).hasSize(1);
        assertThat(row.getFeatures().get(0).getFeature()).isEqualTo(MerchantFeature.COLLECTION);
        assertThat(row.getMerchantCode()).isNull();
    }

    @Test
    @DisplayName("a merchant with no KYB row yet (shouldn't happen, but no silent crash) defaults to PENDING")
    void defaultsToPendingWhenNoKybRowExists() throws Exception {
        Organisation organisation = organisation(2L);
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(organisation), PageRequest.of(0, 25), 1));
        when(organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(2L))).thenReturn(List.of());
        when(kycDocumentRepository.countByOrganisationIdIn(List.of(2L))).thenReturn(List.of());

        MerchantRowResponse row = service.list(filter("created_at", true)).items().get(0);

        assertThat(row.getKybStatus()).isEqualTo("PENDING");
        assertThat(row.getStage()).isEqualTo(Stage.CAPTURED.name());
        assertThat(row.getDocumentCount()).isZero();
    }

    @Test
    @DisplayName("an empty page never calls the batch repositories")
    void emptyPageSkipsBatchLookups() {
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));

        PagedResponse<MerchantRowResponse> result = service.list(filter("created_at", true));

        assertThat(result.items()).isEmpty();
        verify(organisationProductRepository, org.mockito.Mockito.never()).findByOrganisationIdInAndDeletedFalse(anyList());
        verify(kycDocumentRepository, org.mockito.Mockito.never()).countByOrganisationIdIn(anyList());
    }

    @Test
    @DisplayName("totals cover all four stages, in order, as separate count queries over the whole filtered set")
    void totalsCoverEveryStageAsSeparateCounts() {
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));
        when(organisationRepository.count(ArgumentMatchers.<Specification<Organisation>>any())).thenReturn(5L, 2L, 1L, 0L);

        PagedResponse<MerchantRowResponse> result = service.list(filter("created_at", true));

        assertThat(result.totals()).containsExactly(
                org.assertj.core.api.Assertions.entry("CAPTURED", 5L),
                org.assertj.core.api.Assertions.entry("KYB_IN_REVIEW", 2L),
                org.assertj.core.api.Assertions.entry("CONFIGURING", 1L),
                org.assertj.core.api.Assertions.entry("LIVE", 0L));
        verify(organisationRepository, org.mockito.Mockito.times(4)).count(ArgumentMatchers.<Specification<Organisation>>any());
    }

    @Test
    @DisplayName("page 1 maps to Spring Data's 0-indexed page")
    void pageIsOneIndexedAtTheBoundary() {
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));

        service.list(filter("created_at", true));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(organisationRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
    }

    @Test
    @DisplayName("trading_name and created_at sort to their mapped columns; an unknown field is 422 VALIDATION")
    void sortFieldIsValidatedAndMapped() {
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0));

        service.list(filter("trading_name", false));
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(organisationRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getSort())
                .isEqualTo(Sort.by("tradingName").ascending().and(Sort.by(Sort.Direction.DESC, "id")));

        assertThatThrownBy(() -> service.list(filter("not_a_field", false))).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("board returns four ordered stages, with filtered totals and at most twenty newest rows per stage")
    void boardUsesStageQueriesAndFullTotals() {
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(invocation -> {
                    Pageable pageable = invocation.getArgument(1);
                    return new PageImpl<>(List.of(), pageable, 0);
                });
        when(organisationRepository.count(ArgumentMatchers.<Specification<Organisation>>any())).thenReturn(8L, 6L, 3L, 1L);

        MerchantBoardResponse board = service.board("acme", "KE");

        assertThat(board.stages()).extracting(MerchantBoardResponse.StageColumn::stage)
                .containsExactly("CAPTURED", "KYB_IN_REVIEW", "CONFIGURING", "LIVE");
        assertThat(board.stages()).extracting(MerchantBoardResponse.StageColumn::total)
                .containsExactly(8L, 6L, 3L, 1L);
        ArgumentCaptor<Pageable> pageables = ArgumentCaptor.forClass(Pageable.class);
        verify(organisationRepository, org.mockito.Mockito.times(4)).findAll(any(Specification.class), pageables.capture());
        assertThat(pageables.getAllValues()).allSatisfy(pageable -> {
            assertThat(pageable.getPageSize()).isEqualTo(20);
            assertThat(pageable.getPageNumber()).isZero();
            assertThat(pageable.getSort()).isEqualTo(Sort.by("createdAt").descending());
        });
    }

    private static OrganisationDocumentCount documentCount(final long organisationId, final long count) {
        return new OrganisationDocumentCount() {
            @Override
            public Long getOrganisationId() {
                return organisationId;
            }

            @Override
            public long getDocumentCount() {
                return count;
            }
        };
    }

    @Test
    @DisplayName("a row carries contact details, country name, status descriptions, people/user/review counts and who captured it")
    void rowCarriesTheDetailsTablesFilterOn() throws Exception {
        Organisation organisation = organisation(1L);
        organisation.setOrganisationType("LIMITED_COMPANY");
        organisation.setEmail("ops@acme.example");
        organisation.setPhoneNumber("254700000001");
        organisation.setStatusDescription("Active");
        set(organisation.getCountry(), "name", "Kenya");
        OrganisationProduct kyb = organisationProduct(1L, "psp", "MERCHANT", "PENDING");
        kyb.setStatusDescription("Awaiting review");
        when(organisationRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(organisation), PageRequest.of(0, 25), 1));
        when(organisationProductRepository.findByOrganisationIdInAndDeletedFalse(List.of(1L))).thenReturn(List.of(kyb));
        when(kycDocumentRepository.countByOrganisationIdIn(List.of(1L))).thenReturn(List.of(documentCount(1L, 3)));
        when(kycDocumentRepository.countByOrganisationIdInAndStatus(List.of(1L), "UPLOADED")).thenReturn(List.of(documentCount(1L, 1)));
        when(kycDocumentRepository.countLinkedPersonDocumentsByOrganisationIdInAndStatus(List.of(1L), "UPLOADED"))
                .thenReturn(List.of(documentCount(1L, 1)));
        when(organisationPersonRepository.countByOrganisationIdIn(List.of(1L))).thenReturn(List.of(organisationCount(1L, 2)));
        when(organisationUserRepository.countByOrganisationIdIn(List.of(1L))).thenReturn(List.of(organisationCount(1L, 4)));
        AuditLog created = new AuditLog();
        created.setUserAccountId(7L);
        created.setEntityId(1L);
        created.setCreatedAt(Instant.parse("2026-03-10T09:00:00Z"));
        when(auditCreations.firstByEntity(AuditEntityType.ORGANISATION, List.of(1L), AuditAction.MERCHANT_CREATED))
                .thenReturn(java.util.Map.of(1L, created));
        when(accountDirectory.fullNames(List.of(7L))).thenReturn(java.util.Map.of(7L, "Ann Officer"));

        MerchantRowResponse row = service.list(filter("created_at", true)).items().getFirst();

        assertThat(row.getOrganisationType()).isEqualTo("LIMITED_COMPANY");
        assertThat(row.getEmail()).isEqualTo("ops@acme.example");
        assertThat(row.getPhoneNumber()).isEqualTo("254700000001");
        assertThat(row.getCountryName()).isEqualTo("Kenya");
        assertThat(row.getStatusDescription()).isEqualTo("Active");
        assertThat(row.getKybStatusDescription()).isEqualTo("Awaiting review");
        assertThat(row.getDocumentCount()).isEqualTo(3);
        assertThat(row.getDocumentsAwaitingReview()).isEqualTo(2);
        assertThat(row.getPeopleCount()).isEqualTo(2);
        assertThat(row.getUserCount()).isEqualTo(4);
        assertThat(row.getCreatedBy()).isEqualTo(MerchantProfileResponse.Actor.builder().id(7L).name("Ann Officer").at(Instant.parse("2026-03-10T09:00:00Z")).build());
    }

    @Test
    @DisplayName("the profile shows each summary field once at the top level")
    void profileHasNoDuplicateKeys() throws Exception {
        MerchantRowResponse row = MerchantRowResponse.builder().id(1L).email("ops@acme.example").organisationType("LIMITED_COMPANY")
                .createdBy(MerchantProfileResponse.Actor.builder().id(7L).name("Ann Officer").at(Instant.parse("2026-03-10T09:00:00Z")).build()).build();
        String json = new ObjectMapper().findAndRegisterModules()
                .writeValueAsString(MerchantProfileResponse.builder().summary(row).taxNumber("P051").build());

        assertThat(json.split("\"email\"", -1)).hasSize(2);
        assertThat(json.split("\"createdBy\"", -1)).hasSize(2);
        assertThat(json).contains("\"taxNumber\":\"P051\"", "\"organisationType\":\"LIMITED_COMPANY\"");
    }

    @Test
    @DisplayName("sorting is limited to indexed columns: legal_name is a 422 before any query")
    void refusesUnindexedSorts() {
        assertThatThrownBy(() -> service.list(filter("legal_name", false))).isInstanceOf(ValidationException.class);
        verify(organisationRepository, org.mockito.Mockito.never()).findAll(any(Specification.class), any(Pageable.class));
    }

    private static OrganisationCount organisationCount(final long organisationId, final long total) {
        return new OrganisationCount() {
            public Long getOrganisationId() { return organisationId; }
            public long getTotal() { return total; }
        };
    }
}
