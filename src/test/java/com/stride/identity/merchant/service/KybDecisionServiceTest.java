package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.KybDecision;
import com.stride.identity.platform.reference.OrganisationStatus;
import com.stride.identity.platform.reference.DocumentStatus;
import com.stride.identity.platform.reference.OrganisationProductStatus;

import com.stride.identity.merchant.model.MerchantProfileActors;
import com.stride.identity.merchant.dto.KybDecisionRequest;
import com.stride.identity.merchant.dto.MerchantProfileResponse;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.platform.organisation.OrganisationProduct;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.merchant.repository.KycCheckRepository;
import com.stride.identity.platform.organisation.OrganisationProductRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ForbiddenException;
import com.stride.identity.shared.exception.NotFoundException;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class KybDecisionServiceTest {
    @Mock
    OrganisationRepository organisations;
    @Mock
    OrganisationProductRepository products;
    @Mock
    OrganisationPersonRepository people;
    @Mock
    KycDocumentRepository documents;
    @Mock
    KycCheckRepository checks;
    @Mock
    MerchantAuditReader auditReader;
    @Mock
    MerchantProfileService profiles;
    @Mock
    AuditWriter audit;
    @Mock
    MerchantSyncService merchantSyncService;
    KybDecisionService service;
    Instant version = Instant.parse("2026-03-10T09:00:00Z");

    @BeforeEach
    void setUp() {
        service = new KybDecisionService(organisations, products, new KybRecordLoader(people, documents, checks), auditReader,
                profiles, audit, merchantSyncService, Clock.systemUTC());
    }

    private AccessSession actor(long id) {
        return new AccessSession(PrincipalType.USER, id, "family");
    }

    private void creator(long id) {
        when(auditReader.profileActors(12L)).thenReturn(MerchantProfileActors.builder()
                .createdBy(MerchantProfileResponse.Actor.builder().id(id).name("Creator").at(version).build()).build());
    }

    @Test
    void missingMerchantIsNotFoundBeforeTheMakerCheck() {
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.decide(12, new KybDecisionRequest(KybDecision.APPROVE, null), actor(8)))
                .isInstanceOf(NotFoundException.class)
                .hasMessage(MerchantLookup.MERCHANT_NOT_FOUND);
        verifyNoInteractions(auditReader, products, audit, merchantSyncService);
    }

    @Test
    void makerIsRejectedBeforeAnyDecisionOrBlockerQuery() {
        creator(7);
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        assertThatThrownBy(() -> service.decide(12, new KybDecisionRequest(KybDecision.APPROVE, null), actor(7)))
                .isInstanceOf(ForbiddenException.class)
                .satisfies(e -> assertThat(((ForbiddenException) e).getErrorCode()).isEqualTo(ErrorCode.KYB_MAKER_CHECKER));
        verify(organisations, never()).save(any());
        verifyNoInteractions(products, people, documents, checks, audit);
    }

    @Test
    void uploadedDocumentBlocksApprovalAndWritesNothing() {
        creator(7);
        Organisation merchant = new Organisation();
        merchant.setUpdatedAt(version);
        OrganisationProduct kyb = new OrganisationProduct();
        kyb.setStatus(OrganisationProductStatus.PENDING);
        KycDocument document = new KycDocument();
        document.setId(44L);
        document.setStatus(DocumentStatus.UPLOADED);
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));
        when(products.findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(12L, "psp", "MERCHANT")).thenReturn(Optional.of(kyb));
        when(people.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        when(documents.findForMerchant(12L, List.of(-1L))).thenReturn(List.of(document));
        when(checks.findForMerchant(12L, List.of(-1L), List.of(44L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.decide(12, new KybDecisionRequest(KybDecision.APPROVE, null), actor(8)))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> {
                    var failure = (ValidationException) e;
                    assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.KYB_BLOCKED);
                    assertThat(failure.getErrors()).extracting("field").contains("documents.44");
                });
        verify(organisations, never()).save(any());
        verifyNoInteractions(audit, merchantSyncService);
    }

    @Test
    void approvalSendsTheNowActiveMerchantToPaymentServices() {
        creator(7);
        Organisation merchant = new Organisation();
        OrganisationProduct kyb = new OrganisationProduct();
        kyb.setStatus(OrganisationProductStatus.PENDING);
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(merchant));
        when(products.findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(12L, "psp", "MERCHANT")).thenReturn(Optional.of(kyb));
        when(people.findByOrganisationIdAndDeletedFalseAndPerson_DeletedFalseOrderById(12L)).thenReturn(List.of());
        when(documents.findForMerchant(12L, List.of(-1L))).thenReturn(List.of());
        when(checks.findForMerchant(12L, List.of(-1L), List.of(-1L))).thenReturn(List.of());

        service.decide(12, new KybDecisionRequest(KybDecision.APPROVE, null), actor(8));

        assertThat(merchant.getStatus()).isEqualTo(OrganisationStatus.ACTIVE);
        verify(merchantSyncService).sendAfterCommit(merchant);
    }

    @Test
    void rejectionLeavesTheMerchantPendingAndSendsNothing() {
        creator(7);
        OrganisationProduct kyb = new OrganisationProduct();
        kyb.setStatus(OrganisationProductStatus.PENDING);
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(products.findByOrganisationIdAndProduct_CodeAndProductRoleAndDeletedFalse(12L, "psp", "MERCHANT")).thenReturn(Optional.of(kyb));

        service.decide(12, new KybDecisionRequest(KybDecision.REJECT, "Documents unreadable"), actor(8));

        verifyNoInteractions(merchantSyncService);
    }
}
