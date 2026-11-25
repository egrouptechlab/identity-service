package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.usermanagement.event.UserContactChangedEvent;
import com.egroup.creawmerl.platform.usermanagement.event.UserDisabledEvent;
import com.egroup.creawmerl.platform.usermanagement.event.UserInvitedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * auth's part in usermanagement's account changes. usermanagement publishes events instead of
 * calling auth, because auth already depends on it for accounts. The listeners run as the event is
 * published, inside the change's transaction, so a Redis failure rolls the change back; the
 * invitation itself leaves only after the commit ({@code NotificationService}).
 */
@Component
@RequiredArgsConstructor
public class UserEventListener {

    private final PasswordResetService passwordResetService;
    private final SessionService sessionService;
    private final AuthMetrics metrics;

    @EventListener
    public void sendInvitation(final UserInvitedEvent event) {
        passwordResetService.sendInvitation(event.userId(), event.email(), event.phoneNumber());
    }

    /** A code already sent went to the old email or phone, which may not be the user's any more. */
    @EventListener
    public void cancelCodesSentToOldContact(final UserContactChangedEvent event) {
        passwordResetService.cancelReset(event.previousEmail());
    }

    @EventListener
    public void endSessionsOfDisabledUser(final UserDisabledEvent event) {
        sessionService.revokeAllSessions(event.userId());
        metrics.count(AuthMetrics.AuthEvent.ACCOUNT_DISABLED);
    }
}
