package com.egroup.creawmerl.platform.feedback.controller;

import com.egroup.creawmerl.platform.feedback.dto.FeedbackFiltersDto;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackSummaryFiltersDto;
import com.egroup.creawmerl.platform.feedback.dto.UpdateFollowUpDto;
import com.egroup.creawmerl.platform.feedback.service.FeedbackCallbackService;
import com.egroup.creawmerl.platform.feedback.service.FeedbackFollowUpService;
import com.egroup.creawmerl.platform.feedback.service.FeedbackMetricsService;
import com.egroup.creawmerl.platform.feedback.service.FeedbackQueryService;
import com.egroup.creawmerl.shared.dto.ResponseDto;
import com.egroup.creawmerl.shared.web.ResponseUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The portal's participant feedback: list, read, work a follow-up, open a call-back number, and the
 * summary. There is no route that creates, edits or deletes feedback.
 *
 * <p>Served at {@code /feedback} (portal contract, Feedback).
 */
@RestController
@RequestMapping("/feedback")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackQueryService queryService;
    private final FeedbackFollowUpService followUpService;
    private final FeedbackCallbackService callbackService;
    private final FeedbackMetricsService metricsService;

    @GetMapping
    public ResponseEntity<ResponseDto> listFeedback(@Valid @ModelAttribute final FeedbackFiltersDto filters) {
        return ResponseUtils.ok(queryService.listFeedback(filters));
    }

    @GetMapping("/summary")
    public ResponseEntity<ResponseDto> summarise(@Valid @ModelAttribute final FeedbackSummaryFiltersDto filters) {
        return ResponseUtils.ok(metricsService.summarise(filters));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ResponseDto> getFeedback(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(queryService.getFeedback(id));
    }

    @PatchMapping("/{id}/follow-up")
    public ResponseEntity<ResponseDto> updateFollowUp(@PathVariable @Positive final int id, @Valid @RequestBody final UpdateFollowUpDto body) {
        return ResponseUtils.ok(followUpService.updateFollowUp(id, body));
    }

    @GetMapping("/{id}/callback")
    public ResponseEntity<ResponseDto> revealCallback(@PathVariable @Positive final int id) {
        return ResponseUtils.ok(callbackService.revealCallback(id));
    }
}
