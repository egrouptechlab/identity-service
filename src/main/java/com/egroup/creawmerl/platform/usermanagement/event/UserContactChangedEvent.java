package com.egroup.creawmerl.platform.usermanagement.event;

/**
 * A user's email or phone number changed. Published inside the changing transaction; auth cancels
 * any reset or invitation code already sent, which is keyed by {@code previousEmail}.
 */
public record UserContactChangedEvent(int userId, String previousEmail) {
}
