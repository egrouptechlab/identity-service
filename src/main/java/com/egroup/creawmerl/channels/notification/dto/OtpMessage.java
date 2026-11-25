package com.egroup.creawmerl.channels.notification.dto;

import java.time.Duration;

/**
 * A one-time code to deliver. {@link #toString()} leaves out the code and the destination, so the
 * record can't leak them into a log line.
 *
 * @param recipient where the person can be reached
 * @param channel   which of the recipient's contacts to use
 * @param code      the code itself; added to the message at send time and never stored
 * @param purpose   picks the message text
 * @param validity  how long the code works, for the message text
 */
public record OtpMessage(Recipient recipient, Channel channel, String code, OtpPurpose purpose, Duration validity) {

    public enum Channel { SMS, EMAIL }

    public enum OtpPurpose { SIGN_IN, PASSWORD_RESET, INVITATION }

    /** A person's contacts; either may be {@code null}. */
    public record Recipient(String phoneNumber, String email) {
        @Override
        public String toString() {
            return "Recipient[hasPhone=%s, hasEmail=%s]".formatted(phoneNumber != null, email != null);
        }
    }

    @Override
    public String toString() {
        return "OtpMessage[channel=%s, purpose=%s]".formatted(channel, purpose);
    }
}
