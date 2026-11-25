package com.egroup.creawmerl.channels.notification;

import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.channels.notification.service.NotificationService;
import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * The after-commit hook, with Spring's transaction synchronization driven by hand: what a
 * transaction manager does at commit and at rollback.
 */
@DisplayName("NotificationService.sendOtpAfterCommit: messages leave after commit, never after a rollback")
class AfterCommitSendTest {

    private final OtpMessage message = new OtpMessage(new OtpMessage.Recipient("0711203344", null), OtpMessage.Channel.SMS,
            "482913", OtpMessage.OtpPurpose.INVITATION, Duration.ofMinutes(30));
    private final NotificationService notification = mock(NotificationService.class);

    @BeforeEach
    void realHook() {
        doCallRealMethod().when(notification).sendOtpAfterCommit(any());
    }

    @AfterEach
    void clear() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("inside a transaction, the message waits for the commit")
    void sentAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();

        notification.sendOtpAfterCommit(message);
        verify(notification, never()).sendOtp(message);

        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(notification).sendOtp(message);
    }

    @Test
    @DisplayName("a rolled-back transaction sends nothing")
    void notSentAfterRollback() {
        TransactionSynchronizationManager.initSynchronization();

        notification.sendOtpAfterCommit(message);
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));

        verify(notification, never()).sendOtp(message);
    }

    @Test
    @DisplayName("outside a transaction it sends at once, and a failure never reaches the caller")
    void sentAtOnceOutsideTransaction() {
        notification.sendOtpAfterCommit(message);
        verify(notification).sendOtp(message);

        doThrow(new ServiceUnavailableException("We could not send your code.", null)).when(notification).sendOtp(message);
        assertThatCode(() -> notification.sendOtpAfterCommit(message)).doesNotThrowAnyException();
    }
}
