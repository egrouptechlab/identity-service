package com.egroup.creawmerl.pillars.vawg.controller;

import com.egroup.creawmerl.platform.documents.dto.AddDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentReviewRequestDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.vawg.dto.CloseMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.CreateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.dto.MediationCaseFiltersDto;
import com.egroup.creawmerl.pillars.vawg.dto.UpdateMediationCaseDto;
import com.egroup.creawmerl.pillars.vawg.service.CaseDocumentService;
import com.egroup.creawmerl.pillars.vawg.service.MediationCaseService;
import com.egroup.creawmerl.pillars.vawg.service.MediationQueryService;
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
 * The portal's VAWG mediations: list, read (with {@code include=sessions,documents}), open, correct and close.
 *
 * <p>Served at {@code /pillars/vawg/mediation-cases}, replacing {@code ?table=mediation_case}.
 */
@RestController
@RequestMapping("/pillars/vawg/mediation-cases")
@RequiredArgsConstructor
public class MediationCaseController {

    private final MediationQueryService queryService;
    private final MediationCaseService caseService;
    private final CaseDocumentService documentService;

    @GetMapping
    public ResponseEntity<ResponseDto> listCases(@Valid @ModelAttribute final MediationCaseFiltersDto filters) {
        return ResponseUtils.ok(queryService.listCases(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getCase(@PathVariable @Positive final int id, @RequestParam(required = false) final String include) {
        return ResponseUtils.ok(queryService.getCase(id, include));
    }

    @PostMapping
    public ResponseEntity<ResponseDto> openCase(@Valid @RequestBody final CreateMediationCaseDto body) {
        return ResponseUtils.created(caseService.openCase(body));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ResponseDto> editCase(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateMediationCaseDto body) {
        return ResponseUtils.ok(caseService.editCase(id, body));
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<ResponseDto> closeCase(@PathVariable @Positive final int id, @Valid @RequestBody final CloseMediationCaseDto body) {
        return ResponseUtils.ok(caseService.closeCase(id, body));
    }

    @PostMapping("/{id}/documents")
    public ResponseEntity<ResponseDto> addDocument(@PathVariable @Positive final int id, @Valid @RequestBody final AddDocumentRequestDto body) {
        return ResponseUtils.created(documentService.addMediationCaseDocument(id, body));
    }

    @GetMapping("/{id}/documents/{documentId}")
    public ResponseEntity<ResponseDto> downloadDocument(@PathVariable @Positive final int id, @PathVariable @Positive final int documentId) {
        return ResponseUtils.ok(documentService.downloadMediationCaseDocument(id, documentId));
    }

    @PostMapping("/{id}/documents/{documentId}/review")
    public ResponseEntity<ResponseDto> reviewDocument(@PathVariable @Positive final int id, @PathVariable @Positive final int documentId,
                                                       @Valid @RequestBody final DocumentReviewRequestDto body) {
        return ResponseUtils.ok(documentService.reviewMediationCaseDocument(id, documentId, body));
    }
}
