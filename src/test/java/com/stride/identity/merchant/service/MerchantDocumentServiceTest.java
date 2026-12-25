package com.stride.identity.merchant.service;

import com.stride.identity.merchant.model.DocumentOwnerType;
import com.stride.identity.platform.reference.DocumentStatus;

import com.stride.identity.merchant.dto.DocumentUploadRequest;
import com.stride.identity.merchant.mapper.KybDocumentMapper;
import com.stride.identity.merchant.model.KycDocument;
import com.stride.identity.platform.organisation.Organisation;
import com.stride.identity.merchant.repository.KycDocumentRepository;
import com.stride.identity.platform.organisation.OrganisationPersonRepository;
import com.stride.identity.platform.organisation.OrganisationRepository;
import com.stride.identity.platform.audit.AuditWriter;
import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.ErrorCode;
import com.stride.identity.shared.exception.ValidationException;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class MerchantDocumentServiceTest {
    private static final String FILE_URL = "https://files.example.com/kyb/12/cr12.pdf";

    @Mock
    OrganisationRepository organisations;
    @Mock
    OrganisationPersonRepository people;
    @Mock
    KycDocumentRepository documents;
    @Mock
    MerchantOptionsService options;
    @Mock
    MerchantProfileService profiles;
    @Mock
    AuditWriter audit;
    MerchantDocumentService service;
    AccessSession actor = new AccessSession(PrincipalType.USER, 7, "family");

    @BeforeEach
    void setUp() {
        service = new MerchantDocumentService(new MerchantLookup(organisations), new MerchantDocumentOwnership(people), documents, options, profiles,
                new KybDocumentMapper(), audit, Clock.systemUTC());
        when(organisations.findByIdAndDeletedFalse(12L)).thenReturn(Optional.of(new Organisation()));
        lenient().when(options.permitsDocumentType(DocumentOwnerType.ORGANISATION, "CR12")).thenReturn(true);
    }

    private static DocumentUploadRequest organisationDocument(String mimeType) {
        return DocumentUploadRequest.builder().ownerType(DocumentOwnerType.ORGANISATION).documentType("CR12")
                .file(DocumentUploadRequest.FileReference.builder().url(FILE_URL).mimeType(mimeType).sizeBytes(182_334L).build()).build();
    }

    @Test
    void refusesUnsupportedMediaTypeBeforeSaving() {
        assertThatThrownBy(() -> service.upload(12, organisationDocument("text/plain"), actor))
                .isInstanceOf(ValidationException.class);
        verifyNoInteractions(documents, audit);
    }

    @Test
    void refusesAFileUrlAlreadyRegisteredNamingTheField() {
        when(documents.existsByFileUrl(FILE_URL)).thenReturn(true);

        assertThatThrownBy(() -> service.upload(12, organisationDocument("application/pdf"), actor))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> {
                    var failure = (ValidationException) e;
                    assertThat(failure.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE);
                    assertThat(failure.getErrors()).extracting("field").containsExactly("file.url");
                });
        verify(documents, never()).saveAndFlush(any());
        verifyNoInteractions(audit);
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
        assertThat(saved.getValue().getStatus()).isEqualTo(DocumentStatus.UPLOADED);
        verify(audit).record(any());
    }

    @Test
    void linkedMerchantsShareThePersonsDocument() {
        var document = new KycDocument();
        document.setPersonId(42L);
        document.setFileUrl(FILE_URL);
        when(documents.findByIdAndDeletedFalse(44L)).thenReturn(Optional.of(document));
        when(people.existsByOrganisationIdAndPerson_IdAndDeletedFalse(12L, 42L)).thenReturn(true);

        assertThat(service.fileLink(12L, 44L).url()).isEqualTo(FILE_URL);
    }
}
