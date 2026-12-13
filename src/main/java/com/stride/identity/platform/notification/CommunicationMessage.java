package com.stride.identity.platform.notification;

import java.util.List;

/** The communication.requested data payload shared with Collection. */
public record CommunicationMessage(String senderName, String referenceNumber, List<Envelope> envelope) {
    public record Envelope(String mobileNumber, String email, String message,
                           String notificationType) {
        @Override public String toString() { return "Envelope[notificationType=" + notificationType + "]"; }
    }
}
