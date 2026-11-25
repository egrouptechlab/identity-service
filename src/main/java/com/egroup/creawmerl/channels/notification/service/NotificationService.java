package com.egroup.creawmerl.channels.notification.service;

import com.egroup.creawmerl.channels.notification.dto.OtpMessage;
import com.egroup.creawmerl.shared.exception.ServiceUnavailableException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * The only way a module sends a message to a person (plan, module 19). Phase 1 covers one-time
 * codes for auth; templates, providers, email, delivery status and opt-outs come with the full
 * notification module behind this same interface. Until a provider is chosen the
 * implementation is {@link UnconfiguredNotificationService}, which reports every send as failed
 * ({@link LocalNotificationService} on a developer machine and the development server).
 *
 * <p>Callers never build message text and never call a provider directly. Inside a transaction,
 * use {@link #sendOtpAfterCommit}: the message leaves only once the transaction commits, so a
 * rolled-back change never sends one.</p>
 */
public interface NotificationService {

    /**
     * Sends the code now and waits until the delivery system has accepted it. Implementations log
     * and count every failed send in the {@code merl.communication.delivery} metric.
     *
     * @throws ServiceUnavailableException (503) when it was not accepted; never a fake success
     */
    void sendOtp(OtpMessage message);

    /**
     * Sends the code once the current transaction commits (at once outside a transaction, and never
     * after a rollback). For flows whose response must not depend on delivery (password reset must
     * look the same for unknown emails): a failure goes to monitoring, never to the caller.
     */
    default void sendOtpAfterCommit(final OtpMessage message) {
        Runnable send = () -> {
            try {
                sendOtp(message);
            } catch (ServiceUnavailableException e) {
                // sendOtp has logged and counted the failure; the caller must not see it.
            }
        };
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            send.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send.run();
            }
        });
    }

    /** Picks the channel for a recipient: SMS when there is a phone number, otherwise email. */
    static OtpMessage.Channel choosePreferredChannel(final OtpMessage.Recipient recipient) {
        return recipient.phoneNumber() != null && !recipient.phoneNumber().isBlank()
                ? OtpMessage.Channel.SMS
                : OtpMessage.Channel.EMAIL;
    }
}
