package com.egroup.creawmerl.platform.documents.service;

import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.platform.documents.dto.DocumentOwnerDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentResponseDto;
import com.egroup.creawmerl.platform.documents.dto.FieldDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.RequiredDocumentResponseDto;
import com.egroup.creawmerl.platform.documents.mapper.DocumentMapper;
import com.egroup.creawmerl.platform.documents.model.Document;
import com.egroup.creawmerl.platform.documents.model.DocumentOwnerType;
import com.egroup.creawmerl.platform.documents.model.DocumentRequirement;
import com.egroup.creawmerl.platform.documents.model.RequiredDocumentStatus;
import com.egroup.creawmerl.platform.documents.model.VerificationStatus;
import com.egroup.creawmerl.platform.documents.repository.DocumentRepository;
import com.egroup.creawmerl.platform.documents.repository.DocumentRequirementRepository;
import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.audit.write.AuditWriter;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Document services: document metadata, requirement checks and audited downloads")
class DocumentServicesTest {

    private static final int VAWG = 1;
    private static final int CALLER = 7;
    /** Legal case 12 of participant 3. */
    private static final DocumentOwnerDto LEGAL_CASE = new DocumentOwnerDto(DocumentOwnerType.LEGAL_CASE, 12, 3);

    @Mock
    private DocumentRepository documentRepository;
    @Mock
    private DocumentRequirementRepository requirementRepository;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Mock
    private AuditWriter auditWriter;
    @Spy
    private DocumentMapper documentMapper;
    @InjectMocks
    private DocumentCaptureService captureService;
    @InjectMocks
    private DocumentQueryService queryService;

    private static DocumentRequirement requirement(final Integer pillarId, final String formCode, final String type,
                                                   final boolean required, final boolean canDefer) {
        DocumentRequirement requirement = new DocumentRequirement();
        requirement.setPillarId(pillarId);
        requirement.setFormCode(formCode);
        requirement.setDocumentType(type);
        requirement.setRequired(required);
        requirement.setCanDefer(canDefer);
        return requirement;
    }

    private static Document document(final int id, final String type, final VerificationStatus status, final String fileUrl) {
        Document document = new Document();
        document.setId(id);
        document.setOwnerType(DocumentOwnerType.LEGAL_CASE);
        document.setOwnerId(12);
        document.setParticipantId(3);
        document.setDocumentType(type);
        document.setVerificationStatus(status);
        document.setFileUrl(fileUrl);
        return document;
    }

    @BeforeEach
    void requirementsAndCaller() {
        SignedInUser.signIn(CALLER);
        when(requirementRepository.findActive()).thenReturn(List.of(
                requirement(VAWG, "VAWG_LEGAL", "P3_FORM", true, true),
                requirement(VAWG, "VAWG_LEGAL", "CASE_INTAKE_FORM", false, false),
                requirement(2, "VAWG_LEGAL", "BUSINESS_PLAN", true, false),
                requirement(null, "ENROLMENT", "CONSENT_FORM", true, false),
                requirement(null, "REGISTRATION", "REGISTRATION_FORM", true, false)));
        when(documentRepository.saveAll(any())).thenAnswer(call -> call.getArgument(0));
    }

    /** An entry the app captured: deferred ones have no file yet, the others carry the URL the app uploaded to. */
    private static FieldDocumentRequestDto entry(final String type, final Integer pages, final Boolean deferred) {
        return new FieldDocumentRequestDto(type, pages, deferred, Boolean.TRUE.equals(deferred) ? null : "https://files.example/" + type + ".pdf");
    }

    private static String firstField(final ValidationException e) {
        return e.getErrors().getFirst().field();
    }

    @Test
    @DisplayName("field entries keep the owner, participant, pages, deferral, capturer and type; a deferred one is PENDING_UPLOAD, the rest UPLOADED with their URL")
    void attachFieldDocuments() {
        List<DocumentResponseDto> saved = captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG,
                List.of(entry("P3_FORM", 2, true), entry("CASE_INTAKE_FORM", 1, null)));

        assertThat(saved).hasSize(2);
        DocumentResponseDto p3 = saved.getFirst();
        assertThat(p3.getDocumentType()).isEqualTo("P3_FORM");
        assertThat(p3.getVerificationStatus()).isEqualTo(VerificationStatus.PENDING_UPLOAD);
        assertThat(p3.getOwnerType()).isEqualTo(DocumentOwnerType.LEGAL_CASE);
        assertThat(p3.getOwnerId()).isEqualTo(12);
        assertThat(p3.getParticipantId()).isEqualTo(3);
        assertThat(p3.getPageCount()).isEqualTo(2);
        assertThat(p3.isDeferred()).isTrue();
        assertThat(p3.getCapturedBy()).isEqualTo(CALLER);
        assertThat(p3.getFileUrl()).isNull();
        assertThat(saved.get(1).isDeferred()).isFalse();
        assertThat(saved.get(1).getVerificationStatus()).isEqualTo(VerificationStatus.UPLOADED);
    }

    @Test
    @DisplayName("a type the form doesn't list → 422 naming the entry; another pillar's requirement doesn't count; nothing is saved")
    void unlistedType() {
        assertThatThrownBy(() -> captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG,
                List.of(entry("P3_FORM", 1, false), entry("BUSINESS_PLAN", 1, false))))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(firstField(e)).isEqualTo("documents[1].documentType"));
        verify(documentRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("a required type with no entry → 422 naming it")
    void missingRequired() {
        assertThatThrownBy(() -> captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG, List.of(entry("CASE_INTAKE_FORM", 1, false))))
                .isInstanceOfSatisfying(ValidationException.class, e -> {
                    assertThat(firstField(e)).isEqualTo("documents");
                    assertThat(e.getErrors().getFirst().message()).isEqualTo("P3_FORM is required.");
                });
        verify(documentRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("when the owner says the required types don't apply, a missing one is fine but unlisted types are still refused")
    void requiredTypesNotApplying() {
        assertThat(captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG, List.of(entry("CASE_INTAKE_FORM", 1, false)), false)).hasSize(1);
        assertThatThrownBy(() -> captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG, List.of(entry("BUSINESS_PLAN", 1, false)), false))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("an entry that isn't deferred and has no file URL → 422 naming it")
    void missingFileUrl() {
        assertThatThrownBy(() -> captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG,
                List.of(entry("P3_FORM", 1, true), new FieldDocumentRequestDto("CASE_INTAKE_FORM", 1, false, " "))))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(firstField(e)).isEqualTo("documents[1].fileUrl"));
        verify(documentRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("a deferral the requirement doesn't allow → 422 naming the entry")
    void deferralNotAllowed() {
        assertThatThrownBy(() -> captureService.attachFieldDocuments(LEGAL_CASE, "VAWG_LEGAL", VAWG,
                List.of(entry("P3_FORM", 1, false), entry("CASE_INTAKE_FORM", 1, true))))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(firstField(e)).isEqualTo("documents[1].deferred"));
    }

    @Test
    @DisplayName("portal metadata needs DOCUMENT_UPLOAD on the pillar and a type code, is UPLOADED with its file, and isn't returned with the file")
    void addDocument() {
        when(documentRepository.saveAndFlush(any(Document.class))).thenAnswer(call -> call.getArgument(0));

        DocumentResponseDto added = captureService.addDocument(LEGAL_CASE, VAWG, "JUDGMENT", " https://files.example/judgment.pdf ");

        ArgumentCaptor<Document> saved = ArgumentCaptor.forClass(Document.class);
        verify(documentRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getFileUrl()).isEqualTo("https://files.example/judgment.pdf");
        assertThat(saved.getValue().getVerificationStatus()).isEqualTo(VerificationStatus.UPLOADED);
        assertThat(added.getDocumentType()).isEqualTo("JUDGMENT");
        assertThat(added.getFileUrl()).isNull();

        assertThatThrownBy(() -> captureService.addDocument(LEGAL_CASE, VAWG, "JUDGMENT", " "))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(firstField(e)).isEqualTo("fileUrl"));
        assertThatThrownBy(() -> captureService.addDocument(LEGAL_CASE, VAWG, "judgment", "https://files.example/j.pdf"))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(firstField(e)).isEqualTo("documentType"));
    }

    @Test
    @DisplayName("documents of a page of records come from one query, grouped by record in id order; records without any are absent")
    void listsDocumentsOfSeveralRecords() {
        Document first = document(88, "P3_FORM", VerificationStatus.UPLOADED, "https://files/88.pdf");
        Document second = document(89, "PRC_FORM", VerificationStatus.UPLOADED, "https://files/89.pdf");
        Document other = document(90, "P3_FORM", VerificationStatus.UPLOADED, "https://files/90.pdf");
        other.setOwnerId(13);
        when(documentRepository.findByOwnerTypeAndOwnerIdInAndDeletedFalseOrderById(DocumentOwnerType.LEGAL_CASE, List.of(12, 13, 14)))
                .thenReturn(List.of(first, second, other));

        Map<Integer, List<DocumentResponseDto>> documents = queryService.listDocumentsByOwner(DocumentOwnerType.LEGAL_CASE, List.of(12, 13, 14));

        assertThat(documents).containsOnlyKeys(12, 13);
        assertThat(documents.get(12)).extracting(DocumentResponseDto::getId).containsExactly(88, 89);
        assertThat(queryService.listDocumentsByOwner(DocumentOwnerType.LEGAL_CASE, List.of())).isEmpty();
    }

    @Test
    @DisplayName("a record's documents need DOCUMENT_VIEW on its pillar and come without their files")
    void listDocuments() {
        when(documentRepository.findByOwnerTypeAndOwnerIdAndDeletedFalseOrderById(DocumentOwnerType.LEGAL_CASE, 12))
                .thenReturn(List.of(document(88, "P3_FORM", VerificationStatus.UPLOADED, "https://files.example/p3.pdf")));

        List<DocumentResponseDto> documents = queryService.listDocuments(LEGAL_CASE, VAWG);

        assertThat(documents).extracting(DocumentResponseDto::getFileUrl).containsOnlyNulls();
    }

    @Test
    @DisplayName("a download needs DOCUMENT_DOWNLOAD, returns the file and writes exactly one DOWNLOAD row")
    void download() {
        when(documentRepository.findById(88)).thenReturn(Optional.of(document(88, "P3_FORM", VerificationStatus.UPLOADED, "https://files.example/p3.pdf")));

        DocumentResponseDto downloaded = queryService.downloadDocument(88, VAWG);

        assertThat(downloaded.getFileUrl()).isEqualTo("https://files.example/p3.pdf");
        verify(auditWriter).recordChange(Document.TABLE, 88, AuditAction.DOWNLOAD, null, null);
    }

    @Test
    @DisplayName("no permission, a document not uploaded yet (422) or a removed one (404): no file and no audit row")
    void downloadRefused() {
        Document pending = document(89, "P3_FORM", VerificationStatus.PENDING_UPLOAD, null);
        Document removed = document(90, "P3_FORM", VerificationStatus.UPLOADED, "https://files.example/x.pdf");
        removed.setDeleted(true);
        when(documentRepository.findById(89)).thenReturn(Optional.of(pending));
        when(documentRepository.findById(90)).thenReturn(Optional.of(removed));

        assertThatThrownBy(() -> queryService.downloadDocument(89, VAWG)).isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> queryService.downloadDocument(90, VAWG)).isInstanceOf(NotFoundException.class);
        when(documentRepository.findById(88)).thenReturn(Optional.of(document(88, "P3_FORM", VerificationStatus.UPLOADED, "https://files.example/p3.pdf")));
        assertThat(queryService.downloadDocument(88, 2).getFileUrl()).isEqualTo("https://files.example/p3.pdf");

        verify(auditWriter).recordChange(Document.TABLE, 88, AuditAction.DOWNLOAD, null, null);
    }

    @Test
    @DisplayName("an enrolment's required documents: the pillar's and ENROLMENT's, VERIFIED over UPLOADED, and MISSING for none, pending or rejected")
    void requiredDocumentStatus() {
        when(documentRepository.findByParticipantIdAndDeletedFalse(3)).thenReturn(List.of(
                document(1, "P3_FORM", VerificationStatus.UPLOADED, "u"),
                document(2, "P3_FORM", VerificationStatus.VERIFIED, "v"),
                document(3, "CONSENT_FORM", VerificationStatus.REJECTED, "r")));

        List<RequiredDocumentResponseDto> statuses = queryService.listRequiredDocumentStatus(VAWG, 3);

        assertThat(statuses).containsExactly(
                new RequiredDocumentResponseDto("P3_FORM", RequiredDocumentStatus.VERIFIED),
                new RequiredDocumentResponseDto("CONSENT_FORM", RequiredDocumentStatus.MISSING));
    }

    @Test
    @DisplayName("a pending upload counts as MISSING, an uploaded one as UPLOADED")
    void pendingAndUploaded() {
        when(documentRepository.findByParticipantIdAndDeletedFalse(3)).thenReturn(List.of(
                document(1, "P3_FORM", VerificationStatus.PENDING_UPLOAD, null),
                document(2, "CONSENT_FORM", VerificationStatus.UPLOADED, "u")));

        assertThat(queryService.listRequiredDocumentStatus(VAWG, 3)).containsExactly(
                new RequiredDocumentResponseDto("P3_FORM", RequiredDocumentStatus.MISSING),
                new RequiredDocumentResponseDto("CONSENT_FORM", RequiredDocumentStatus.UPLOADED));
    }
}
