package com.stride.onboarding.merchant.service;

import com.stride.onboarding.merchant.dto.DocumentUploadRequest;
import com.stride.onboarding.merchant.mapper.KybDocumentMapper;
import com.stride.onboarding.merchant.model.KycDocument;
import com.stride.onboarding.merchant.model.Organisation;
import com.stride.onboarding.merchant.repository.KycDocumentRepository;
import com.stride.onboarding.merchant.repository.OrganisationPersonRepository;
import com.stride.onboarding.merchant.repository.OrganisationRepository;
import com.stride.onboarding.shared.audit.AuditWriter;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.exception.ValidationException;
import java.time.Clock;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MerchantDocumentServiceTest {
    private static final String FILE_URL = "https://files.example.com/kyb/12/cr12.pdf";

    @Mock OrganisationRepository organisations;
    @Mock OrganisationPersonRepository people;
    @Mock KycDocumentRepository documents;
    @Mock MerchantOptionsService options;
    @Mock MerchantProfileService profiles;
    @Mock AuditWriter audit;
    MerchantDocumentService service;
    AccessSession actor = new AccessSession(AccessSession.PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() {
        service = new MerchantDocumentService(new MerchantLookup(organisations), people, documents, options, profiles,
                new KybDocumentMapper(), audit, Clock.systemUTC());
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        when(options.permitsDocumentType("ORGANISATION", "CR12")).thenReturn(true);
    }

    private static DocumentUploadRequest organisationDocument(final String mimeType) {
        return new DocumentUploadRequest("ORGANISATION", null, "CR12", null,
                new DocumentUploadRequest.FileReference(FILE_URL, mimeType, 182_334L));
    }

    @Test
    void refusesUnsupportedMediaTypeBeforeSaving() {
        assertThatThrownBy(() -> service.upload(12, organisationDocument("text/plain"), actor))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(documents, audit);
    }

    @Test
    void savesTheUrlTheFrontendUploadedTo() {
        when(documents.saveAndFlush(any())).thenAnswer(call -> {
            KycDocument saved = call.getArgument(0);
            saved.setId(44L);
            return saved;
        });

        service.upload(12, organisationDocument("application/pdf"), actor);

        ArgumentCaptor<KycDocument> saved = ArgumentCaptor.forClass(KycDocument.class);
        verify(documents).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getFileUrl()).isEqualTo(FILE_URL);
        assertThat(saved.getValue().getOrganisationId()).isEqualTo(12L);
        assertThat(saved.getValue().getStatus()).isEqualTo("UPLOADED");
        verify(audit).record(any());
    }
}
