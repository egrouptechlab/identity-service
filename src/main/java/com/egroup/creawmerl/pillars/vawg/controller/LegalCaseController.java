package com.egroup.creawmerl.pillars.vawg.controller;

import com.egroup.creawmerl.platform.documents.dto.AddDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentReviewRequestDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.vawg.dto.CloseLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateLegalCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.VawgRecordFiltersDto;
import com.egroup.creawmerl.pillars.vawg.service.CaseDocumentService;
import com.egroup.creawmerl.pillars.vawg.service.LegalCaseClosureService;
import com.egroup.creawmerl.pillars.vawg.service.LegalCaseIntakeService;
import com.egroup.creawmerl.pillars.vawg.service.LegalCaseUpdateService;
import com.egroup.creawmerl.pillars.vawg.service.LegalQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The portal's VAWG legal cases: list, read (with {@code include=documents,counselling,courtSessions,mediation}),
 * open (also from a mediation), correct and close.
 *
 * <p>Served at {@code /pillars/vawg/legal-cases}, replacing {@code ?table=legal_case}.
 */
@RestController
@RequestMapping("/pillars/vawg/legal-cases")
@RequiredArgsConstructor
public class LegalCaseController {

    private final LegalQueryService queryService;
    private final LegalCaseIntakeService intakeService;
    private final LegalCaseUpdateService updateService;
    private final LegalCaseClosureService closureService;
    private final CaseDocumentService documentService;

    @GetMapping
    public ResponseEntity<ResponseDto> listCases(@Valid @ModelAttribute final VawgRecordFiltersDto filters) {
        return ResponseUtils.ok(queryService.listCases(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getCase(@PathVariable @Positive final int id, @RequestParam(required = false) final String include) {
        return ResponseUtils.ok(queryService.getCase(id, include));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> openCase(@Valid @RequestBody final CreateLegalCaseDto body) {
        return ResponseUtils.created(intakeService.openCase(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> correctCase(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateLegalCaseDto body) {
        return ResponseUtils.ok(updateService.correctCase(id, body));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ResponseDto> closeCase(@PathVariable @Positive final int id, @Valid @RequestBody final CloseLegalCaseDto body) {
        return ResponseUtils.ok(closureService.closeCase(id, body));
    }

    @PostMapping("/{id}/documents")
    public ResponseEntity<ResponseDto> addDocument(@PathVariable @Positive final int id, @Valid @RequestBody final AddDocumentRequestDto body) {
        return ResponseUtils.created(documentService.addLegalCaseDocument(id, body));
    }

    @GetMapping("/{id}/documents/{documentId}")
    public ResponseEntity<ResponseDto> downloadDocument(@PathVariable @Positive final int id, @PathVariable @Positive final int documentId) {
        return ResponseUtils.ok(documentService.downloadLegalCaseDocument(id, documentId));
    }

    @PostMapping("/{id}/documents/{documentId}/review")
    public ResponseEntity<ResponseDto> reviewDocument(@PathVariable @Positive final int id, @PathVariable @Positive final int documentId,
                                                       @Valid @RequestBody final DocumentReviewRequestDto body) {
        return ResponseUtils.ok(documentService.reviewLegalCaseDocument(id, documentId, body));
    }
}
