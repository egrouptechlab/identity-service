package com.stride.identity.platform.account;

import com.stride.identity.platform.notification.CommunicationOutboxWriter;
import com.stride.identity.shared.exception.ValidationException;
import com.stride.identity.shared.util.Hashing;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountInvitationServiceTest {
    @Mock MerchantAccountInvitationRepository invitations;
    @Mock UserAccountRepository accounts;
    @Mock CommunicationOutboxWriter communication;
    @Mock PasswordEncoder passwords;
    AccountInvitationService service;

    @BeforeEach void setup() {
        service = new AccountInvitationService(invitations, accounts, communication, passwords,
                Clock.fixed(Instant.parse("2026-12-10T08:00:00Z"), ZoneOffset.UTC));
    }

    @Test void inviteSavesOnlyTokenHashAndQueuesEmail() {
        UserAccount account = new UserAccount();
        account.setId(42L);
        service.invite(account, "ann@example.com");
        ArgumentCaptor<MerchantAccountInvitation> saved = ArgumentCaptor.forClass(MerchantAccountInvitation.class);
        verify(invitations).save(saved.capture());
        assertThat(saved.getValue().getTokenHash()).hasSize(64);
        assertThat(saved.getValue().getExpiresAt()).isEqualTo("2026-12-11T08:00:00");
        verify(communication).requestEmail(startsWith("merchant-invitation:42:"), eq("ann@example.com"), any());
    }

    @Test void completingInvitationActivatesAccountOnce() {
        MerchantAccountInvitation invitation = new MerchantAccountInvitation();
        invitation.setUserAccountId(42L);
        invitation.setExpiresAt(LocalDateTime.parse("2026-12-11T08:00:00"));
        UserAccount account = new UserAccount();
        account.setUserType("MERCHANT");
        account.setStatus("PENDING");
        when(invitations.findByTokenHash(Hashing.hashSha256("code"))).thenReturn(Optional.of(invitation));
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(passwords.encode("chosen-password-123")).thenReturn("hash");
        service.completeInvitation("code", "chosen-password-123");
        assertThat(account.getStatus()).isEqualTo("ACTIVE");
        assertThat(account.getPasswordHash()).isEqualTo("hash");
        assertThat(invitation.getConsumedAt()).isNotNull();
        assertThatThrownBy(() -> service.completeInvitation("code", "chosen-password-123"))
                .isInstanceOf(ValidationException.class);
    }

    @Test void resendsAnExpiredInvitationAndReplacesTheToken() {
        UserAccount account = new UserAccount();
        account.setId(42L);
        account.setUserType("MERCHANT");
        account.setStatus("PENDING");
        MerchantAccountInvitation invitation = new MerchantAccountInvitation();
        invitation.setUserAccountId(42L);
        invitation.setTokenHash("old-hash");
        invitation.setLastIssuedAt(LocalDateTime.parse("2026-12-10T07:54:00"));
        when(invitations.findByUserAccountId(42L)).thenReturn(Optional.of(invitation));
        assertThat(service.resend(account, "ann@example.com")).isTrue();
        assertThat(invitation.getTokenHash()).isNotEqualTo("old-hash");
        verify(communication).requestEmail(startsWith("merchant-invitation:42:"), eq("ann@example.com"), any());
    }
}
