package com.egroup.creawmerl.platform.feedback.service;

import com.egroup.creawmerl.platform.feedback.dto.CallerSession;
import com.egroup.creawmerl.platform.feedback.dto.ChannelFeedbackRequestDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelReceiptDto;
import com.egroup.creawmerl.platform.feedback.dto.ChannelRef;
import com.egroup.creawmerl.platform.feedback.dto.FeedbackReceiptDto;
import com.egroup.creawmerl.platform.feedback.mapper.FeedbackChannelMapper;
import com.egroup.creawmerl.shared.exception.ValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.Optional;

/**
 * Saves a finished flow from the channels service through {@link FeedbackService}, which holds every feedback
 * rule. What this adds is the caller: the participant and how they were identified come from the caller token,
 * never from the request, and a {@code subjectRef} or {@code programmeRef} is resolved only from that caller's own
 * context, so another person's session can never be named. The calling phone becomes the call-back number only
 * when the caller said it is safe and the flow is one that is followed up; otherwise it is dropped here and never
 * reaches the row or the audit payload.
 */
@Service
@RequiredArgsConstructor
public class ChannelSubmissionService {

    static final String SESSION_ENDED = "This caller session has ended.";
    static final String NOT_IN_LIST = "Choose from the list.";

    private final CallerTokenService callerTokens;
    private final FeedbackService feedbackService;
    private final FeedbackChannelMapper mapper;

    /**
     * A flow already saved under its {@code sourceRef} answers replay first, so a retry whose token has expired
     * since still gets 200. Otherwise 422 on {@code callerToken} for an expired token, and on the ref field for a
     * ref this caller wasn't given.
     */
    public ChannelReceiptDto submit(final ChannelFeedbackRequestDto request) {
        Optional<FeedbackReceiptDto> saved = feedbackService.findSaved(request.getSourceRef());
        if (saved.isPresent()) return mapper.toReceipt(saved.get());
        CallerSession caller = request.getCallerToken() == null ? null : callerTokens.find(request.getCallerToken())
                .orElseThrow(() -> ValidationException.field("callerToken", SESSION_ENDED));
        ChannelRef ref = resolve(caller, request.getSubjectRef(), "subjectRef");
        if (ref == null) ref = resolve(caller, request.getProgrammeRef(), "programmeRef");
        String callbackPhone = request.isSafeToCall() && request.getType().isFollowedUp() ? request.getPhone() : null;

        return mapper.toReceipt(feedbackService.submit(mapper.toSubmission(request, caller, ref, callbackPhone), operationOf(request)));
    }

    private static ChannelRef resolve(final CallerSession caller, final String ref, final String field) {
        if (ref == null) return null;
        ChannelRef resolved = caller == null ? null : caller.refs().get(ref);
        if (resolved == null) throw ValidationException.field(field, NOT_IN_LIST);
        return resolved;
    }

    /** The audit endpoint: the channel and the flow, such as {@code ussd/session-rating}. */
    private static String operationOf(final ChannelFeedbackRequestDto request) {
        return request.getChannel().name().toLowerCase(Locale.ROOT) + "/"
                + request.getType().name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
