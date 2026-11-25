package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.support.SignedInUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.globally;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
class AccessAdministrationServiceTest {

    @Mock private PermissionEvaluator evaluator;
    @Mock private GrantResolver resolver;
    @Mock private com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository userRoleRepository;
    @InjectMocks private AccessAdministrationService service;

    @Test
    void onlyLockedCanonicalNonAdministratorBundlesCanBeDelegated() {
        var canonical = role(1, "PROGRAM_FIELD_OFFICER");
        assertThat(service.canDelegate(canonical)).isFalse();
        canonical.setSystemRole(true);
        assertThat(service.canDelegate(canonical)).isTrue();
        canonical.setCode("CUSTOM");
        assertThat(service.canDelegate(canonical)).isFalse();
        canonical.setCode("SYSTEM_ADMIN");
        assertThat(service.canDelegate(canonical)).isFalse();
    }

    @Test
    void rejectsSelfAndPeerAdministratorsIncludingInactiveAccounts() {
        SignedInUser.signIn(1);
        assertThatThrownBy(() -> service.requireManagedTarget(1)).isInstanceOf(ForbiddenException.class);
        when(resolver.resolveAuthorityIgnoringStatus(2)).thenReturn(globally("ACCESS_MANAGE"));
        assertThatThrownBy(() -> service.requireManagedTarget(2)).isInstanceOf(ForbiddenException.class);
        when(resolver.resolveAuthorityIgnoringStatus(3)).thenReturn(globally("RECORD_READ", "RECORD_UPDATE"));
        assertThatCode(() -> service.requireManagedTarget(3)).doesNotThrowAnyException();
    }

    @Test
    void delegationRequiresItsExplicitPermission() {
        assertThat(service.isAccessAdministrator()).isFalse();
        when(evaluator.holdsAnywhere(PermissionCode.ACCESS_MANAGE)).thenReturn(true);
        assertThat(service.isAccessAdministrator()).isTrue();
    }

    @Test
    void superAdministratorCanManagePeerAdminsButNotOwnServiceEligibility() {
        SignedInUser.signIn(1);
        when(userRoleRepository.isSystemSuperAdministrator(1)).thenReturn(true);
        assertThat(service.isSuperAdministrator()).isTrue();
        assertThatCode(() -> service.requireManagedTarget(2)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.requireManagedTarget(1)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void canonicalBundleWithAccessManagementCannotBeDelegatedByIt() {
        var canonical = role(1, "PROGRAM_FIELD_OFFICER");
        canonical.setSystemRole(true);
        when(userRoleRepository.findActivePermissionCodes(1)).thenReturn(java.util.List.of("ACCESS_MANAGE"));
        assertThat(service.canDelegate(canonical)).isFalse();
    }
}
