package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantRow;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleAssignmentRow;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessResolutionTest {

    @Mock
    private UserRoleRepository userRoleRepository;
    @InjectMocks
    private GrantResolver grantResolver;

    @Test
    void eachGrantIsHeldForItsAssignmentsPillarAndUnsupportedCodesAreDropped() {
        when(userRoleRepository.findGrantRowsOfActiveUser(4)).thenReturn(List.of(
                new GrantRow("USER_READ", null, 10, 100),
                new GrantRow("RECORD_READ", 1, 11, 101),
                new GrantRow("RECORD_READ", 2, 12, 102),
                new GrantRow("OLD_SCOPED_PERMISSION", 1, 14, 104)));

        Authority authority = grantResolver.resolveAuthority(4);

        assertThat(authority.toGrants()).containsExactly(
                new GrantResponseDto("RECORD_READ", 1),
                new GrantResponseDto("RECORD_READ", 2),
                new GrantResponseDto("USER_READ", null));
        assertThat(authority.codes()).containsExactlyInAnyOrder("RECORD_READ", "USER_READ");
        assertThat(authority.holds("RECORD_READ", 2)).isTrue();
        assertThat(authority.holds("RECORD_READ", 3)).isFalse();
    }

    @Test
    void excludesOnlyMatchingRolePermissionRowsWhenBuildingAuthority() {
        when(userRoleRepository.findGrantRowsOfActiveUser(4)).thenReturn(List.of(
                new GrantRow("USER_READ", null, 10, 100),
                new GrantRow("USER_READ", null, 11, 101),
                new GrantRow("USER_WRITE", null, 11, 102)));

        Authority authority = grantResolver.resolveAuthorityWithout(4, row -> row.rolePermissionId() == 100);

        assertThat(authority.holds("USER_READ")).isTrue();
        assertThat(authority.holds("USER_WRITE")).isTrue();
    }

    @Test
    void returnsSortedDistinctRoleNames() {
        when(userRoleRepository.findActiveRoleAssignments(4)).thenReturn(List.of(
                new RoleAssignmentRow("Reviewer", 1),
                new RoleAssignmentRow("Administrator", null),
                new RoleAssignmentRow("Reviewer", 2)));

        assertThat(grantResolver.findRoleNames(4)).containsExactly("Administrator", "Reviewer");
        verify(userRoleRepository).findActiveRoleAssignments(4);
    }
}
