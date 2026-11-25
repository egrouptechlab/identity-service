package com.egroup.creawmerl.platform.feedback.dto;

/** What saving a channel submission returns: its reference, and whether it was already saved. */
public record ChannelReceiptDto(String reference, boolean replay) {
}
