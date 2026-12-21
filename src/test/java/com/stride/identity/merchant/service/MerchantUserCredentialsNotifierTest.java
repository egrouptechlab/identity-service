package com.stride.identity.merchant.service;

import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MerchantUserCredentialsNotifierTest {
    @Mock
    CommunicationOutboxWriter communication;

    MerchantUserCredentialsNotifier notifier;

    @BeforeEach
    void setup() {
        notifier = new MerchantUserCredentialsNotifier(communication);
        doCallRealMethod().when(communication).requestSmsOrEmail(any(), any(), any(), any());
    }

    @Test
    void sendsByMobileNumberWhenOneIsOnFile() {
        notifier.sendCredentials(42L, "ann@example.com", "Tr0ub4dor!xyz", "ann@example.com", "254700000000");

        verify(communication).requestSms(startsWith("merchant-user-credentials:42:"), eq("254700000000"),
                contains("Tr0ub4dor!xyz"));
        verify(communication, never()).requestEmail(any(), any(), any());
    }

    @Test
    void fallsBackToEmailWhenNoMobileNumberIsOnFile() {
        notifier.sendCredentials(42L, "ann@example.com", "Tr0ub4dor!xyz", "ann@example.com", null);

        verify(communication).requestEmail(startsWith("merchant-user-credentials:42:"), eq("ann@example.com"),
                contains("Tr0ub4dor!xyz"));
        verify(communication, never()).requestSms(any(), any(), any());
    }

    @Test
    void fallsBackToEmailWhenMobileNumberIsBlank() {
        notifier.sendCredentials(42L, "ann@example.com", "Tr0ub4dor!xyz", "ann@example.com", "   ");

        verify(communication).requestEmail(startsWith("merchant-user-credentials:42:"), eq("ann@example.com"),
                contains("Tr0ub4dor!xyz"));
        verify(communication, never()).requestSms(any(), any(), any());
    }
}
