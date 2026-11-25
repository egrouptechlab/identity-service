package com.egroup.creawmerl.pillars.wros.controller;

import com.egroup.creawmerl.pillars.wros.dto.AddAssessmentDocumentDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentCheckDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.dto.CreateAssessmentScoreDto;
import com.egroup.creawmerl.pillars.wros.dto.UpdateAssessmentCheckDto;
import com.egroup.creawmerl.pillars.wros.dto.UpdateAssessmentDto;
import com.egroup.creawmerl.pillars.wros.service.AssessmentDocumentCheckService;
import com.egroup.creawmerl.pillars.wros.service.AssessmentDocumentService;
import com.egroup.creawmerl.pillars.wros.service.AssessmentIntakeService;
import com.egroup.creawmerl.pillars.wros.service.AssessmentQueryService;
import com.egroup.creawmerl.pillars.wros.service.AssessmentRecommendationService;
import com.egroup.creawmerl.pillars.wros.service.AssessmentScoreService;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.web.ResponseUtils;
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

@RestController
@RequestMapping("/assessments")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentQueryService queryService;
    private final AssessmentIntakeService intakeService;
    private final AssessmentScoreService scoreService;
    private final AssessmentDocumentCheckService checkService;
    private final AssessmentRecommendationService recommendationService;
    private final AssessmentDocumentService documentService;

    @GetMapping
    public ResponseEntity<ResponseDto> listAssessments(@Valid @ModelAttribute final FiltersDto filters,
                                                        @RequestParam(required = false) final String include) {
        return ResponseUtils.ok(queryService.listAssessments(filters, include));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getAssessment(@PathVariable @Positive final int id,
                                                      @RequestParam(required = false) final String include) {
        return ResponseUtils.ok(queryService.getAssessment(id, include));
    }

    @PostMapping(params = "!table")
    public ResponseEntity<ResponseDto> createAssessment(@Valid @RequestBody final CreateAssessmentDto body) {
        return ResponseUtils.created(intakeService.createAssessment(body));
    }

    @PostMapping(params = "table=organisation_assessment_score")
    public ResponseEntity<ResponseDto> recordScore(@Valid @RequestBody final CreateAssessmentScoreDto body) {
        return ResponseUtils.created(scoreService.recordScore(body));
    }

    @PostMapping(params = "table=assessment_document_check")
    public ResponseEntity<ResponseDto> createCheck(@Valid @RequestBody final CreateAssessmentCheckDto body) {
        return ResponseUtils.created(checkService.createCheck(body));
    }

    @PostMapping(params = "table=document")
    public ResponseEntity<ResponseDto> addDocument(@Valid @RequestBody final AddAssessmentDocumentDto body) {
        return ResponseUtils.created(documentService.addDocument(body));
    }

    @PostMapping(params = "table")
    public ResponseEntity<ResponseDto> unsupportedCreateTable(@RequestParam final String table) {
        throw ValidationException.field("table", UserMessages.NOT_AN_ALLOWED_VALUE);
    }

    @PatchMapping(path = "/{id}", params = "!table")
    public ResponseEntity<ResponseDto> updateRecommendation(@PathVariable @Positive final int id,
                                                             @Valid @RequestBody final UpdateAssessmentDto body) {
        return ResponseUtils.ok(recommendationService.updateRecommendation(id, body));
    }

    @PatchMapping(path = "/{id}", params = "table=assessment_document_check")
    public ResponseEntity<ResponseDto> markCheckObtained(@PathVariable @Positive final int id,
                                                         @Valid @RequestBody final UpdateAssessmentCheckDto body) {
        return ResponseUtils.ok(checkService.markObtained(id, body));
    }

    @PatchMapping(path = "/{id}", params = "table")
    public ResponseEntity<ResponseDto> unsupportedUpdateTable(@PathVariable @Positive final int id,
                                                               @RequestParam final String table) {
        throw ValidationException.field("table", UserMessages.NOT_AN_ALLOWED_VALUE);
    }
}
