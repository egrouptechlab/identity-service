package com.egroup.creawmerl.platform.feedback.dto;

/** The unmasked call-back number and the time of day the caller asked for. */
public record FeedbackCallbackDto(String callbackPhone, String callbackTime) {
}
