package com.egroup.creawmerl.platform.feedback.controller;

import com.egroup.creawmerl.platform.feedback.dto.ChannelFeedbackRequestDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelReferenceDataDto;
import com.egroup.creawmerl.platform.feedback.dto.IdentifyCallerRequestDto;
import com.egroup.creawmerl.platform.feedback.service.ChannelIdentificationService;
import com.egroup.creawmerl.platform.feedback.service.ChannelReferenceDataService;
import com.egroup.creawmerl.platform.feedback.service.ChannelSubmissionService;
import com.egroup.creawmerl.platform.feedback.service.FeedbackOptionsService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The private channel API the channels service (USSD now, WhatsApp later) uses for everything it needs from MERL:
 * identifying a caller, the caller's context, reference data and saving finished flows. Only a third-party client
 * session reaches it (RoutePermissionManager), and the proxy keeps it off the internet. Thin: validates and calls
 * the services, which hold every rule.
 *
 * <p>Served at {@code /channel} (channel API contract: {@code docs/participant-feedback-design.md} §3).
 */
@RestController
@RequestMapping("/channel")
@RequiredArgsConstructor
public class FeedbackChannelController {

    private final ChannelIdentificationService identificationService;
    private final FeedbackOptionsService optionsService;
    private final ChannelReferenceDataService referenceDataService;
    private final ChannelSubmissionService submissionService;

    @PostMapping("/callers/identify")
    public ResponseEntity<ResponseDto> identify(@Valid @RequestBody final IdentifyCallerRequestDto body) {
        return ResponseUtils.ok(identificationService.identify(body));
    }

    @GetMapping("/callers/{token}/context")
    public ResponseEntity<ResponseDto> context(@PathVariable final String token) {
        return ResponseUtils.ok(optionsService.buildContext(token));
    }

    /** 304 with no body when {@code If-None-Match} carries the current {@code ETag}. */
    @GetMapping("/reference-data")
    public ResponseEntity<ResponseDto> referenceData(@RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) final String ifNoneMatch) {
        ChannelReferenceDataDto data = referenceDataService.referenceData();
        String etag = "\"" + referenceDataService.etagOf(data) + "\"";
        if (etag.equals(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).build();
        }
        return ResponseEntity.ok().eTag(etag).body(ResponseDto.success(HttpStatus.OK, data));
    }

    @PostMapping("/feedback")
    public ResponseEntity<ResponseDto> submit(@Valid @RequestBody final ChannelFeedbackRequestDto body) {
        return ResponseUtils.ok(submissionService.submit(body));
    }
}
