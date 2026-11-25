package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.audit.write.AuditAction;
import com.egroup.creawmerl.platform.audit.write.AuditWriter;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackCallbackDto;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Opens a call-back number for the person making the call: the only place it leaves unmasked. Needs
 * {@code FEEDBACK_UPDATE} for the feedback's pillar, and writes one {@code REVEAL} audit row each time.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackCallbackService {

    private final FeedbackQueryService queryService;
    private final FeedbackAccess access;
    private final AuditWriter auditWriter;

    /** The number and the time asked for; 404 when the feedback has no call-back number. */
    @Transactional
    public FeedbackCallbackDto revealCallback(final int feedbackId) {
        Feedback feedback = queryService.findVisibleFeedback(feedbackId);
        access.requireToHandle(feedback);
        if (feedback.getCallbackPhone() == null) {
            throw new NotFoundException("This feedback has no call-back number.");
        }
        auditWriter.recordChange(Feedback.TABLE, feedback.getId(), AuditAction.REVEAL, null, null);
        log.info("[FEEDBACK][Callback] call-back number opened: feedbackId={}", feedback.getId());
        return new FeedbackCallbackDto(feedback.getCallbackPhone(), feedback.getCallbackTime());
    }
}
