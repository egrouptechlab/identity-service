package com.stride.identity.platform.accesscontrol;

import static org.assertj.core.api.Assertions.assertThat;
import com.stride.identity.platform.reference.ChannelAccessStatus;
import com.stride.identity.platform.reference.AccountStatus;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.account.UserChannelAccess;
import com.stride.identity.platform.account.UserChannelAccessRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ActiveRoleAssignmentsTest {
    @Test
    void blockedBackOfficeUserHasNoUsableRoles() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        RoleAssignmentRepository assignments = mock(RoleAssignmentRepository.class);
        UserChannelAccessRepository channels = mock(UserChannelAccessRepository.class);
        UserAccount user = new UserAccount();
        user.setId(7L);
        user.setUserType("STAFF");
        user.setStatus(AccountStatus.ACTIVE);
        when(accounts.findById(7L)).thenReturn(Optional.of(user));
        UserChannelAccess access = new UserChannelAccess();
        access.setStatus(ChannelAccessStatus.BLOCKED);
        when(channels.findByUserAccountIdAndChannel(7L, "BACK_OFFICE")).thenReturn(Optional.of(access));

        var active = new ActiveRoleAssignments(assignments, accounts, mock(OrganisationUserRepository.class), channels);

        assertThat(active.forUser(7L)).isEmpty();
        verifyNoInteractions(assignments);
    }

    @Test
    void aUserWhoMustChangeTheirPasswordHasNoUsableRoles() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        RoleAssignmentRepository assignments = mock(RoleAssignmentRepository.class);
        UserAccount user = new UserAccount();
        user.setId(7L);
        user.setUserType("STAFF");
        user.setStatus(AccountStatus.ACTIVE);
        user.setPasswordChangeRequired(true);
        when(accounts.findById(7L)).thenReturn(Optional.of(user));

        var active = new ActiveRoleAssignments(assignments, accounts, mock(OrganisationUserRepository.class), mock(UserChannelAccessRepository.class));

        assertThat(active.forUser(7L)).isEmpty();
        verifyNoInteractions(assignments);
    }
}
