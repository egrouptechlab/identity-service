package com.stride.identity.platform.accesscontrol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.stride.identity.platform.account.StaffChannelAccess;
import com.stride.identity.platform.account.StaffChannelAccessRepository;
import com.stride.identity.platform.account.UserAccount;
import com.stride.identity.platform.account.UserAccountRepository;
import com.stride.identity.platform.organisation.OrganisationUserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ActiveRoleAssignmentsTest {
    @Test
    void blockedBackOfficeStaffHasNoUsableRoles() {
        UserAccountRepository accounts = mock(UserAccountRepository.class);
        RoleAssignmentRepository assignments = mock(RoleAssignmentRepository.class);
        StaffChannelAccessRepository channels = mock(StaffChannelAccessRepository.class);
        UserAccount staff = new UserAccount();
        staff.setId(7L);
        staff.setUserType("STAFF");
        staff.setStatus("ACTIVE");
        when(accounts.findById(7L)).thenReturn(Optional.of(staff));
        StaffChannelAccess access = new StaffChannelAccess();
        access.setStatus("BLOCKED");
        when(channels.findByUserAccountIdAndChannel(7L, "BACK_OFFICE")).thenReturn(Optional.of(access));

        var active = new ActiveRoleAssignments(assignments, accounts,
                mock(OrganisationUserRepository.class), channels);

        assertThat(active.forUser(7L)).isEmpty();
        verifyNoInteractions(assignments);
    }
}
