package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.documents.dto.*;
import com.egroup.creawmerl.platform.documents.mapper.DocumentMapper;
import com.egroup.creawmerl.platform.documents.model.*;
import com.egroup.creawmerl.platform.documents.repository.*;
import com.egroup.creawmerl.reporting.mapper.ReportDocumentMapper;
import com.egroup.creawmerl.platform.audit.write.*;
import com.egroup.creawmerl.shared.exception.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.*;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(SignedInUser.class)
class ReportingDocumentServicesTest {
    private final DocumentRepository documents = mock(DocumentRepository.class);
    private final DocumentRequirementRepository requirements = mock(DocumentRequirementRepository.class);
    private final AuditWriter audit = mock(AuditWriter.class);
    private final DocumentMapper mapper = new DocumentMapper();
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-25T00:00:00Z"), ZoneOffset.UTC);
    private final ReportDocumentCaptureService uploads = new ReportDocumentCaptureService(documents, mapper);
    private final DocumentQueryService queries = new DocumentQueryService(documents, requirements, audit, mapper);
    private final DocumentReviewService reviews = new DocumentReviewService(documents, mapper, clock);

    @BeforeEach
    void setUp() {
        when(documents.saveAndFlush(any())).thenAnswer(invocation -> {
            Document document = invocation.getArgument(0); document.setId(8); return document;
        });
        SignedInUser.signIn(7);
    }

    @Test
    void portalUploadPermissionAndMetadata() throws Exception {
        var saved = uploads.createPortalDocument(new CreatePortalDocumentRequestDto(
                "narrative_report", 4, null, "report", "mock://reports/8.pdf", 2), 3);
        assertThat(saved.getDocumentType()).isEqualTo("REPORT");
        assertThat(saved.getCapturedBy()).isEqualTo(7);
        assertThat(saved.getVerificationStatus()).isEqualTo(VerificationStatus.UPLOADED);
        var json = new ObjectMapper();
        String metadata = json.writeValueAsString(new ReportDocumentMapper().toDto(saved));
        assertThat(metadata).contains("\"ownerType\":\"narrative_report\"", "\"isDeleted\":false")
                .doesNotContain("fileUrl", "mock://reports/8.pdf");
        assertThat(uploads.createPortalDocument(new CreatePortalDocumentRequestDto(
                "grant_report", 4, null, "report", "mock://reports/8.pdf", 1), 3).getId()).isEqualTo(8);
    }

    @Test
    void reviewsUploadedDocument() {
        Document document = uploaded();
        when(documents.findById(8)).thenReturn(Optional.of(document));
        var reviewed = reviews.reviewDocument(8, 3, new DocumentReviewRequestDto(VerificationStatus.VERIFIED));
        assertThat(reviewed.getVerificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(reviewed.getVerifiedBy()).isEqualTo(7);
        assertThat(reviewed.getVerifiedAt()).isEqualTo(clock.instant());
        assertThatThrownBy(() -> reviews.reviewDocument(8, 3, new DocumentReviewRequestDto(VerificationStatus.REJECTED)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void downloadsWithAudit() {
        when(documents.findById(8)).thenReturn(Optional.of(uploaded()));
        assertThat(queries.downloadReportDocument(8, 3).getFileUrl()).isEqualTo("mock://reports/8.pdf");
        verify(audit, times(1)).recordChange(Document.TABLE, 8, AuditAction.DOWNLOAD, null, null);
    }

    @Test
    void reportReadNeverGrantsDownloadsOfSurvivorDocuments() {
        Document survivor = uploaded();
        survivor.setOwnerType(DocumentOwnerType.LEGAL_CASE);
        when(documents.findById(8)).thenReturn(Optional.of(survivor));
        assertThatThrownBy(() -> queries.downloadReportDocument(8, 3)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(audit);
        assertThat(queries.downloadDocument(8, 3).getFileUrl()).isEqualTo("mock://reports/8.pdf");
        verify(audit).recordChange(Document.TABLE, 8, AuditAction.DOWNLOAD, null, null);
    }

    @Test
    void submissionRequiresAnUploadedDocumentWithTheExactLogicalOwner() {
        Document document = uploaded();
        when(documents.findById(8)).thenReturn(Optional.of(document));
        queries.requireUploadedDocument(8, DocumentOwnerType.GRANT_REPORT, 4);
        assertThatThrownBy(() -> queries.requireUploadedDocument(8, DocumentOwnerType.GRANT_REPORT, 5))
                .isInstanceOf(NotFoundException.class);
        document.setVerificationStatus(VerificationStatus.REJECTED);
        assertThatThrownBy(() -> queries.requireUploadedDocument(8, DocumentOwnerType.GRANT_REPORT, 4))
                .isInstanceOf(ValidationException.class);
        document.setVerificationStatus(VerificationStatus.PENDING_UPLOAD);
        assertThatThrownBy(() -> queries.requireUploadedDocument(8, DocumentOwnerType.GRANT_REPORT, 4))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void rejectsPhysicalTableDocumentOwner() {
        assertThatThrownBy(() -> uploads.createPortalDocument(new CreatePortalDocumentRequestDto(
                "wee_grant_reports", 4, null, "report", "mock://reports/8.pdf", 1), 3))
                .isInstanceOf(ValidationException.class);
    }

    private Document uploaded() {
        Document document = new Document();
        document.setId(8); document.setOwnerType(DocumentOwnerType.GRANT_REPORT); document.setOwnerId(4);
        document.setDocumentType("REPORT"); document.setFileUrl("mock://reports/8.pdf");
        document.setVerificationStatus(VerificationStatus.UPLOADED);
        return document;
    }
}
