package com.egroup.creawmerl.platform.auth.service;

import com.egroup.creawmerl.platform.usermanagement.event.UserContactChangedEvent;
import com.egroup.creawmerl.platform.usermanagement.event.UserDisabledEvent;
import com.egroup.creawmerl.platform.usermanagement.event.UserInvitedEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserEventListener: auth's part in account changes")
class UserEventListenerTest {

    @Mock
    private PasswordResetService passwordResetService;
    @Mock
    private SessionService sessionService;
    @Mock
    private AuthMetrics metrics;
    @InjectMocks
    private UserEventListener listener;

    @Test
    @DisplayName("a new user is sent the set-password invitation")
    void invitation() {
        listener.sendInvitation(new UserInvitedEvent(4, "mary@creaw.org", "0711908823"));
        verify(passwordResetService).sendInvitation(4, "mary@creaw.org", "0711908823");
    }

    @Test
    @DisplayName("a change of email or phone cancels the code sent to the old contact")
    void contactChanged() {
        listener.cancelCodesSentToOldContact(new UserContactChangedEvent(4, "old@creaw.org"));
        verify(passwordResetService).cancelReset("old@creaw.org");
    }

    @Test
    @DisplayName("a disabled user's sessions end at once")
    void disabled() {
        listener.endSessionsOfDisabledUser(new UserDisabledEvent(4));
        verify(sessionService).revokeAllSessions(4);
    }
}
