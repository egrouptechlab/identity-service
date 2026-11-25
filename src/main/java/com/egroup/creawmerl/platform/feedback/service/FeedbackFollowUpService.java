package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.audit.write.Auditable;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackResponseDto;
import com.egroup.creawmerl.platform.feedback.dto.UpdateFollowUpDto;
import com.egroup.creawmerl.platform.feedback.model.Feedback;
import com.egroup.creawmerl.platform.feedback.model.FeedbackFollowUp;
import com.egroup.creawmerl.platform.feedback.model.FollowUpStatus;
import com.egroup.creawmerl.platform.feedback.repository.FeedbackFollowUpRepository;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

import static com.egroup.creawmerl.shared.util.TextUtils.trimToNull;

/**
 * Staff work on a problem report or call-back request, with {@code FEEDBACK_UPDATE}: take it or let it go,
 * move it forward ({@code NEW → IN_PROGRESS → RESOLVED → CLOSED}, skipping allowed, never back), and keep
 * notes. Resolving needs notes; {@code CLOSED} is final. The submission itself never changes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackFollowUpService {

    private final FeedbackQueryService queryService;
    private final FeedbackFollowUpRepository followUpRepository;
    private final FeedbackAccess access;
    private final Clock clock;

    /** Applies the change and returns the feedback; 422 for a change the rules refuse, 403 without the code for its pillar. */
    @Auditable(payloadIndex = 1)
    @Transactional
    public FeedbackResponseDto updateFollowUp(final int feedbackId, final UpdateFollowUpDto dto) {
        Feedback feedback = queryService.findVisibleFeedback(feedbackId);
        FeedbackFollowUp followUp = followUpRepository.findByFeedbackId(feedbackId)
                .orElseThrow(() -> ValidationException.field("followUp", "This feedback has no follow-up."));
        access.requireToHandle(feedback);
        int caller = CurrentUser.requireId();
        String notes = dto.notes() == null ? followUp.getNotes() : trimToNull(dto.notes());
        FollowUpStatus status = checkedStatus(followUp, dto, notes);
        checkUnassign(followUp, dto, caller);

        if (Boolean.TRUE.equals(dto.assignToMe())) followUp.setAssignedTo(caller);
        if (Boolean.FALSE.equals(dto.assignToMe())) followUp.setAssignedTo(null);
        followUp.setNotes(notes);
        Instant now = clock.instant();
        if (status != followUp.getFollowUpStatus()) {
            followUp.setFollowUpStatus(status);
            if (!status.isOpen() && followUp.getResolvedAt() == null) followUp.setResolvedAt(now);
        }
        followUp.setLastHandledBy(caller);
        followUp.setLastHandledAt(now);
        followUpRepository.saveAndFlush(followUp);
        log.info("[FEEDBACK][FollowUp] follow-up updated: feedbackId={}, status={}", feedbackId, status);
        return queryService.toResponseDto(feedback);
    }

    /** The status after the change; 422 for an empty change, a closed follow-up, a step back, or resolving without notes. */
    private static FollowUpStatus checkedStatus(final FeedbackFollowUp followUp, final UpdateFollowUpDto dto, final String notes) {
        if (dto.status() == null && dto.assignToMe() == null && dto.notes() == null) {
            throw ValidationException.field("status", "Send status, assignToMe or notes.");
        }
        FollowUpStatus current = followUp.getFollowUpStatus();
        if (current == FollowUpStatus.CLOSED) {
            throw ValidationException.field("status", "This follow-up is closed.");
        }
        FollowUpStatus next = dto.status() == null ? current : dto.status();
        if (next.ordinal() < current.ordinal()) {
            throw ValidationException.field("status", "This follow-up can't go back to that status.");
        }
        if (next == FollowUpStatus.RESOLVED && notes == null) {
            throw ValidationException.field("notes", "Say what was done.");
        }
        return next;
    }

    /** 422 when someone other than the assignee lets an assigned follow-up go. */
    private static void checkUnassign(final FeedbackFollowUp followUp, final UpdateFollowUpDto dto, final int caller) {
        if (Boolean.FALSE.equals(dto.assignToMe()) && followUp.getAssignedTo() != null && !Objects.equals(followUp.getAssignedTo(), caller)) {
            throw ValidationException.field("assignToMe", "Only the person it's assigned to can let it go.");
        }
    }
}
