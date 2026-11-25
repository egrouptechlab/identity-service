package com.egroup.creawmerl.platform.feedback.dto;

/** What saving a submission returns: the row, its reference, and whether it was already saved. */
public record FeedbackReceiptDto(int feedbackId, String reference, boolean replay) {
}
