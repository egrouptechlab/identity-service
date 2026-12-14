package com.stride.identity.platform.notification;

import java.util.List;

/** The {@code communication.requested} data payload Communication Service consumes (the same shape Collection sends). */
public record CommunicationMessage(String senderName, String referenceNumber, List<Envelope> envelope) {
    public record Envelope(String mobileNumber, String email, String message,
                           String notificationType) {
        @Override public String toString() { return "Envelope[notificationType=" + notificationType + "]"; }
    }
}
