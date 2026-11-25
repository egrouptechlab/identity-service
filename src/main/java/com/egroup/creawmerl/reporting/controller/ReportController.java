package com.egroup.creawmerl.reporting.controller;

import com.egroup.creawmerl.platform.documents.dto.CreatePortalDocumentRequestDto;
import com.egroup.creawmerl.reporting.dto.CreateNarrativeReportDto;
import com.egroup.creawmerl.reporting.dto.ReportCalendarFiltersDto;
import com.egroup.creawmerl.reporting.dto.SubmitNarrativeReportDto;
import com.egroup.creawmerl.reporting.service.report.NarrativeReportUpdateService;
import com.egroup.creawmerl.reporting.service.report.ReportCalendarQueryService;
import com.egroup.creawmerl.reporting.service.report.ReportCatalogQueryService;
import com.egroup.creawmerl.reporting.service.report.ReportDocumentService;
import com.egroup.creawmerl.shared.dto.FieldErrorDto;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import com.egroup.creawmerl.pillars.wee.dto.SubmitGrantReportDto;
import com.egroup.creawmerl.pillars.wee.service.GrantReportUpdateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private static final Set<String> CALENDAR_PARAMS =
            Set.of("calendar", "page", "pageSize", "pillarId", "ownerId", "status", "search", "facet");
    private final ReportCalendarQueryService calendarQueryService;
    private final ReportCatalogQueryService catalogQueryService;
    private final NarrativeReportUpdateService narrativeReportUpdateService;
    private final GrantReportUpdateService grantReportUpdateService;
    private final ReportDocumentService reportDocumentService;

    @GetMapping(params = {"calendar=true", "!catalog"})
    public ResponseEntity<ResponseDto> getCalendar(@Valid @ModelAttribute final ReportCalendarFiltersDto filters,
                                                   @RequestParam
                                                   final MultiValueMap<String, String> params) {
        validateQueryParams(params, CALENDAR_PARAMS);
        return ResponseUtils.ok(calendarQueryService.getCalendar(filters));
    }

    @GetMapping(params = {"catalog=true", "!calendar"})
    public ResponseEntity<ResponseDto> getCatalog(
            @RequestParam final MultiValueMap<String, String> params) {
        validateQueryParams(params, Set.of("catalog"));
        return ResponseUtils.ok(catalogQueryService.getCatalog());
    }

    @GetMapping
    public ResponseEntity<ResponseDto> invalidGet() {
        throw ValidationException.field("calendar", "Specify calendar=true or catalog=true.");
    }

    @PostMapping(params = "!table")
    public ResponseEntity<ResponseDto> createNarrativeReport(@Valid @RequestBody final CreateNarrativeReportDto body) {
        return ResponseUtils.created(narrativeReportUpdateService.createNarrativeReport(body));
    }

    @PostMapping(params = "table=document")
    public ResponseEntity<ResponseDto> createReportDocument(@Valid @RequestBody final CreatePortalDocumentRequestDto body) {
        return ResponseUtils.created(reportDocumentService.createReportDocument(body));
    }

    @PatchMapping(value = "/{id}", params = "!table")
    public ResponseEntity<ResponseDto> submitNarrativeReport(@PathVariable @Positive final Integer id,
                                                             @Valid @RequestBody final SubmitNarrativeReportDto body) {
        return ResponseUtils.ok(narrativeReportUpdateService.submitNarrativeReport(id, body));
    }

    @PatchMapping(value = "/{id}", params = "table=grant_report")
    public ResponseEntity<ResponseDto> submitGrantReport(@PathVariable @Positive final Integer id,
                                                         @Valid @RequestBody final SubmitGrantReportDto body) {
        return ResponseUtils.ok(grantReportUpdateService.submitGrantReport(id, body));
    }

    @GetMapping(value = "/{id}", params = {"table=document", "download=true"})
    public ResponseEntity<ResponseDto> downloadReportDocument(@PathVariable @Positive final Integer id) {
        return ResponseUtils.ok(reportDocumentService.downloadReportDocument(id));
    }

    private static void validateQueryParams(final MultiValueMap<String, String> params, final Set<String> allowed) {
        List<String> unknown = params.keySet().stream().filter(key -> !allowed.contains(key)).toList();
        if (!unknown.isEmpty()) {
            throw new ValidationException(UserMessages.INVALID_INPUT,
                    unknown.stream().map(key -> new FieldErrorDto(key, FieldErrorDto.INVALID,
                            UserMessages.QUERY_PARAMETER_NOT_ACCEPTED)).toList());
        }
        for (Map.Entry<String, List<String>> entry : params.entrySet()) {
            if (entry.getValue().size() != 1) {
                throw ValidationException.field(entry.getKey(), UserMessages.NOT_AN_ALLOWED_VALUE);
            }
        }
    }
}
