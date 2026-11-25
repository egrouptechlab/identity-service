package com.egroup.creawmerl.platform.feedback.dto;

import com.egroup.creawmerl.platform.feedback.model.FeedbackChannel;
import com.egroup.creawmerl.platform.feedback.model.FeedbackType;
import com.egroup.creawmerl.platform.feedback.model.SourceMode;
import com.egroup.creawmerl.shared.util.UserMessages;
import com.egroup.creawmerl.shared.validation.ValidationPatterns;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

import java.time.Instant;
import java.util.Map;

/**
 * One finished flow from the channels service ({@code POST /channel/feedback}). The caller comes from
 * {@code callerToken} (none: anonymous), the subject from {@code subjectRef} or {@code programmeRef}, both refs
 * from that caller's context. {@code toString()} leaves out the token, the phone, the comment and the answers.
 */
@Data
public class ChannelFeedbackRequestDto {

    @ToString.Exclude
    @Size(max = 64, message = UserMessages.TOO_LONG)
    private String callerToken;

    @NotNull(message = UserMessages.REQUIRED)
    private FeedbackChannel channel;

    private SourceMode sourceMode;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 80, message = UserMessages.TOO_LONG)
    private String sourceRef;

    @NotBlank(message = UserMessages.REQUIRED)
    @Size(max = 12, message = UserMessages.TOO_LONG)
    private String reference;

    @NotNull(message = UserMessages.REQUIRED)
    private FeedbackType type;

    @Size(max = 40, message = UserMessages.TOO_LONG)
    private String subjectRef;

    @Size(max = 40, message = UserMessages.TOO_LONG)
    private String programmeRef;

    private Integer partnerInstitutionId;

    private Integer countyId;

    private Integer rating;

    @Size(max = 40, message = UserMessages.TOO_LONG)
    private String categoryCode;

    @ToString.Exclude
    private Map<String, String> answers;

    @ToString.Exclude
    @Size(max = 500, message = UserMessages.TOO_LONG)
    private String comment;

    /** The calling phone; kept as the call-back number only when {@code safeToCall} and the type is followed up. */
    @ToString.Exclude
    @NotBlank(message = UserMessages.REQUIRED)
    @Pattern(regexp = ValidationPatterns.PHONE, message = UserMessages.PHONE_FORMAT)
    private String phone;

    private boolean safeToCall;

    @Size(max = 20, message = UserMessages.TOO_LONG)
    private String callbackTime;

    @Size(max = 5, message = UserMessages.TOO_LONG)
    private String language;

    @NotNull(message = UserMessages.REQUIRED)
    private Instant submittedAt;
}
