package com.egroup.creawmerl.platform.enrolment.controller;

import com.egroup.creawmerl.platform.documents.dto.AddDocumentRequestDto;
import com.egroup.creawmerl.platform.documents.dto.DocumentReviewRequestDto;
import com.egroup.creawmerl.platform.enrolment.dto.FieldSubmissionFiltersDto;
import com.egroup.creawmerl.platform.enrolment.dto.ReviewFieldSubmissionDto;
import com.egroup.creawmerl.platform.enrolment.service.FieldSubmissionDocumentService;
import com.egroup.creawmerl.platform.enrolment.service.FieldSubmissionQueryService;
import com.egroup.creawmerl.platform.enrolment.service.FieldSubmissionReviewService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The portal's review of the stage events the field app captured: list them, read one, and approve or flag it.
 *
 * <p>Served at {@code /field-submissions} (portal contract, Field submissions).
 */
@RestController
@RequestMapping("/field-submissions")
@RequiredArgsConstructor
public class FieldSubmissionController {

    private final FieldSubmissionQueryService queryService;
    private final FieldSubmissionReviewService reviewService;
    private final FieldSubmissionDocumentService documentService;

    @GetMapping
    public ResponseEntity<ResponseDto> listFieldSubmissions(@Valid @ModelAttribute final FieldSubmissionFiltersDto filters) {
        return ResponseUtils.ok(queryService.listFieldSubmissions(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getFieldSubmission(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getFieldSubmission(id));
    }

    @PostMapping("/{id}/review")
    public ResponseEntity<ResponseDto> reviewFieldSubmission(@PathVariable @Positive final int id, @Valid @RequestBody final ReviewFieldSubmissionDto body) {
        return ResponseUtils.ok(reviewService.reviewFieldSubmission(id, body));
    }

    @PostMapping("/{id}/documents")
    public ResponseEntity<ResponseDto> addDocument(@PathVariable @Positive final int id, @Valid @RequestBody final AddDocumentRequestDto body) {
        return ResponseUtils.created(documentService.addDocument(id, body));
    }

    @GetMapping("/{id}/documents/{documentId}")
    public ResponseEntity<ResponseDto> downloadDocument(@PathVariable @Positive final int id, @PathVariable @Positive final int documentId) {
        return ResponseUtils.ok(documentService.downloadDocument(id, documentId));
    }

    @PostMapping("/{id}/documents/{documentId}/review")
    public ResponseEntity<ResponseDto> reviewDocument(@PathVariable @Positive final int id, @PathVariable @Positive final int documentId,
                                                       @Valid @RequestBody final DocumentReviewRequestDto body) {
        return ResponseUtils.ok(documentService.reviewDocument(id, documentId, body));
    }
}
