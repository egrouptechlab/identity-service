package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateUserRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserRoleMapper;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.egroup.creawmerl.platform.usermanagement.AccessRows.assignment;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.atPillar;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.globally;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.role;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;

@ExtendWith({MockitoExtension.class, SignedInUser.class})
@DisplayName("UserRoleService: role assignments (Task 01 §8 items 7 and 8)")
class UserRoleServiceTest {

    private static final int CALLER = 1;
    private static final int VAWG = 1;
    private static final int WEE = 2;

    @Mock
    private UserRoleRepository userRoleRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private PillarDirectory pillarDirectory;
    @Mock
    private PermissionEvaluator permissionEvaluator;
    @Mock
    private AccessAdministrationService accessAdministrationService;
    @Spy
    private UserRoleMapper userRoleMapper;
    @InjectMocks
    private UserRoleService service;

    @BeforeEach
    void rows() {
        SignedInUser.signIn(CALLER);
        lenient().when(userRepository.findById(2)).thenReturn(Optional.of(user(2, "cynthia.officer")));
        lenient().when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "CASE_OFFICER")));
        lenient().when(pillarDirectory.isActive(VAWG)).thenReturn(true);
        lenient().when(pillarDirectory.findNamesById()).thenReturn(Map.of(VAWG, "VAWG pillar"));
        lenient().when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("RECORD_READ"));
    }

    @Test
    @DisplayName("a caller holding the role's permissions for all pillars can assign it for one pillar")
    void grantWithinOwnAccess() {
        when(permissionEvaluator.getAuthority()).thenReturn(globally("RECORD_READ"));

        assertThat(service.assignRole(new CreateUserRoleDto(2, 10, VAWG)).getPillarName()).isEqualTo("VAWG pillar");

        when(pillarDirectory.isActive(WEE)).thenReturn(true);
        assertThat(service.assignRole(new CreateUserRoleDto(2, 10, WEE)).getPillarId()).isEqualTo(WEE);
        assertThat(service.assignRole(new CreateUserRoleDto(2, 10, null)).getPillarId()).isNull();
    }

    @Test
    @DisplayName("a duplicate assignment, including an all-pillar one, is 422 DUPLICATE")
    void duplicate() {
        when(userRoleRepository.findAssignment(2, 10, null)).thenReturn(Optional.of(assignment(5, 2, 10, null)));

        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, null)))
                .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
    }

    @Test
    @DisplayName("an inactive pillar or user can't be given a role")
    void inactiveTargets() {
        when(pillarDirectory.isActive(WEE)).thenReturn(false);
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, WEE))).isInstanceOf(ValidationException.class);

        var disabled = user(3, "old.user");
        disabled.setStatus(RecordStatus.INACTIVE.name());
        when(userRepository.findById(3)).thenReturn(Optional.of(disabled));
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(3, 10, null))).isInstanceOf(ValidationException.class);
        verify(userRoleRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("a caller can't revoke their own role")
    void ownRole() {
        when(userRoleRepository.findById(5)).thenReturn(Optional.of(assignment(5, CALLER, 10, null)));
        when(userRepository.findById(CALLER)).thenReturn(Optional.of(user(CALLER, "grace.admin")));
        when(permissionEvaluator.coversAccessOf(CALLER)).thenReturn(true);

        assertThatThrownBy(() -> service.updateAssignment(5, new UpdateStatusDto(RecordStatus.INACTIVE))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("a caller can't revoke a role from someone with more access, but can from someone they cover")
    void revoke() {
        when(userRoleRepository.findById(5)).thenAnswer(call -> Optional.of(assignment(5, 2, 10, VAWG)));
        when(permissionEvaluator.coversAccessOf(2)).thenReturn(false, true);

        assertThatThrownBy(() -> service.updateAssignment(5, new UpdateStatusDto(RecordStatus.INACTIVE))).isInstanceOf(ForbiddenException.class);
        assertThat(service.updateAssignment(5, new UpdateStatusDto(RecordStatus.INACTIVE)).getStatus()).isEqualTo(RecordStatus.INACTIVE.name());
        verify(userRoleRepository).saveAndFlush(any(UserRole.class));
    }

    @Test
    @DisplayName("a caller holding the role's permissions for one pillar can assign it there, but not elsewhere or for all pillars")
    void grantIsCheckedForTheAssignmentsPillar() {
        when(permissionEvaluator.getAuthority()).thenReturn(atPillar(VAWG, "RECORD_READ"));
        lenient().when(pillarDirectory.isActive(VAWG + 1)).thenReturn(true);

        assertThat(service.assignRole(new CreateUserRoleDto(2, 10, VAWG)).getPillarName()).isEqualTo("VAWG pillar");
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, VAWG + 1))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, null))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("switching an assignment back on is checked like a new grant")
    void reactivate() {
        UserRole off = assignment(5, 2, 10, VAWG);
        off.setStatus(RecordStatus.INACTIVE.name());
        when(userRoleRepository.findById(5)).thenReturn(Optional.of(off));
        when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("RECORD_WRITE"));
        when(permissionEvaluator.getAuthority()).thenReturn(globally("RECORD_READ"));

        assertThatThrownBy(() -> service.updateAssignment(5, new UpdateStatusDto(RecordStatus.ACTIVE))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void delegateCanAssignAndRevokeCanonicalRoleWithoutDomainGrants() {
        var canonical = role(10, "PROGRAM_FIELD_OFFICER");
        canonical.setSystemRole(true);
        when(roleRepository.findById(10)).thenReturn(Optional.of(canonical));
        when(accessAdministrationService.isAccessAdministrator()).thenReturn(true);
        when(accessAdministrationService.canDelegate(canonical)).thenReturn(true);

        assertThat(service.assignRole(new CreateUserRoleDto(2, 10, VAWG)).getRoleName()).isEqualTo(canonical.getName());
        when(userRoleRepository.findById(5)).thenReturn(Optional.of(assignment(5, 2, 10, VAWG)));
        assertThat(service.updateAssignment(5, new UpdateStatusDto(RecordStatus.INACTIVE)).getStatus()).isEqualTo("INACTIVE");
        verify(accessAdministrationService, org.mockito.Mockito.times(2)).requireManagedTarget(2);
        verify(permissionEvaluator, never()).getAuthority();
    }

    @Test
    void delegateCannotManageProtectedTargetOrBypassCustomRoleCoverage() {
        when(accessAdministrationService.isAccessAdministrator()).thenReturn(true);
        doThrow(new ForbiddenException("Protected target.")).when(accessAdministrationService).requireManagedTarget(2);
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, VAWG))).isInstanceOf(ForbiddenException.class);
        verify(userRoleRepository, never()).saveAndFlush(any());
    }

    @Test
    void customRoleStillNeedsCoverageForDelegates() {
        when(accessAdministrationService.isAccessAdministrator()).thenReturn(true);
        when(permissionEvaluator.getAuthority()).thenReturn(globally("ACCESS_MANAGE"));
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, VAWG))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void administratorAssignmentAndCustomAccessManageGrantRequireBootstrap() {
        when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "SYSTEM_ADMIN")));
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, null))).isInstanceOf(ForbiddenException.class);
        when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "CUSTOM")));
        when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("ACCESS_MANAGE"));
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, null))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void superAdministratorCanAssignAndRevokeItAdministratorButNotBootstrapSuperRole() {
        when(accessAdministrationService.isSuperAdministrator()).thenReturn(true);
        when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "SYSTEM_ADMIN")));
        when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("ACCESS_MANAGE"));
        when(permissionEvaluator.getAuthority()).thenReturn(globally("ACCESS_MANAGE"));
        assertThat(service.assignRole(new CreateUserRoleDto(2, 10, null)).getPillarId()).isNull();
        when(userRoleRepository.findById(5)).thenReturn(Optional.of(assignment(5, 2, 10, null)));
        when(permissionEvaluator.coversAccessOf(2)).thenReturn(true);
        assertThat(service.deleteAssignment(5).isDeleted()).isTrue();
        when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "SYSTEM_SUPER_ADMIN")));
        assertThatThrownBy(() -> service.assignRole(new CreateUserRoleDto(2, 10, null))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.restoreAssignment(5)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void delegatedReactivationStillRequiresAnActiveUserRoleAndPillar() {
        var canonical = role(10, "PROGRAM_FIELD_OFFICER");
        canonical.setSystemRole(true);
        when(roleRepository.findById(10)).thenReturn(Optional.of(canonical));
        when(accessAdministrationService.isAccessAdministrator()).thenReturn(true);
        when(accessAdministrationService.canDelegate(canonical)).thenReturn(true);
        var off = assignment(5, 2, 10, VAWG);
        off.setStatus("INACTIVE");
        when(userRoleRepository.findById(5)).thenReturn(Optional.of(off));
        when(pillarDirectory.isActive(VAWG)).thenReturn(false);
        assertThatThrownBy(() -> service.updateAssignment(5, new UpdateStatusDto(RecordStatus.ACTIVE))).isInstanceOf(ValidationException.class);
    }
}
