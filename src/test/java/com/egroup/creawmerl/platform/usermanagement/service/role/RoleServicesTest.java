package com.egroup.creawmerl.platform.usermanagement.service.role;

import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.shared.exception.ErrorCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.ValidationException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.dto.CreatePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.CreateRolePermissionDto;
import com.egroup.creawmerl.platform.usermanagement.dto.PermissionMatrixResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateRoleDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UpdateStatusDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.PermissionMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.RoleMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.RolePermissionMapper;
import com.egroup.creawmerl.platform.usermanagement.model.Role;
import com.egroup.creawmerl.platform.usermanagement.model.RolePermission;
import com.egroup.creawmerl.platform.usermanagement.repository.PermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RolePermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.GrantResolver;
import com.egroup.creawmerl.platform.usermanagement.service.access.AccessAdministrationService;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static com.egroup.creawmerl.platform.usermanagement.AccessRows.atPillar;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.globally;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.grant;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.permission;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.role;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Roles, permissions and role-permission grants (Task 01 §8 items 8 and 9). */
@DisplayName("Role and permission services")
class RoleServicesTest {

    private static final int CALLER = 1;

    @Nested
    @ExtendWith({MockitoExtension.class, SignedInUser.class})
    @DisplayName("RoleService")
    class Roles {

        @Mock
        private RoleRepository roleRepository;
        @Mock
        private RolePermissionRepository rolePermissionRepository;
        @Mock
        private PermissionRepository permissionRepository;
        @Mock
        private UserRoleRepository userRoleRepository;
        @Mock
        private PermissionEvaluator permissionEvaluator;
        @Mock
        private GrantResolver grantResolver;
        @Mock
        private AccessAdministrationService accessAdministrationService;
        @Spy
        private RoleMapper roleMapper;
        @Spy
        private RolePermissionMapper rolePermissionMapper;
        @InjectMocks
        private RoleService service;

        @BeforeEach
        void caller() {
            SignedInUser.signIn(CALLER);
        }

        @Test
        @DisplayName("role codes are unique ignoring case")
        void duplicateCode() {
            when(roleRepository.existsByCodeIgnoreCase("CASE_OFFICER")).thenReturn(true);

            assertThatThrownBy(() -> service.createRole(new CreateRoleDto("CASE_OFFICER", "Case officer", null)))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        }

        @Test
        @DisplayName("system roles can't be edited")
        void systemRole() {
            Role system = role(10, "SYSTEM_ADMIN");
            system.setSystemRole(true);
            when(roleRepository.findById(10)).thenReturn(Optional.of(system));

            assertThatThrownBy(() -> service.updateRole(10, new UpdateRoleDto("Renamed", null, null, null))).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void superAdministratorCanEditOtherSystemRolesButNeverItsOwnBundle() {
            Role system = role(10, "SYSTEM_ADMIN");
            system.setSystemRole(true);
            when(roleRepository.findById(10)).thenReturn(Optional.of(system));
            when(accessAdministrationService.isSuperAdministrator()).thenReturn(true);
            assertThat(service.updateRole(10, new UpdateRoleDto("IT Administrator", null, null, null)).getName())
                    .isEqualTo("IT Administrator");

            system.setCode("SYSTEM_SUPER_ADMIN");
            assertThatThrownBy(() -> service.deleteRole(10)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.restoreRole(10)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.createRole(new CreateRoleDto("system_super_admin", "Super", null)))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        void customAccessAdministratorBundlesAreAlsoBootstrapOnly() {
            when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "CUSTOM")));
            when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("ACCESS_MANAGE"));
            assertThatThrownBy(() -> service.updateRole(10, new UpdateRoleDto("Renamed", null, null, null))).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.deleteRole(10)).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.restoreRole(10)).isInstanceOf(ForbiddenException.class);
            verify(roleRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a role held by someone with more access can't be disabled")
        void holderWithMoreAccess() {
            when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "HEAD_MERL")));
            when(userRoleRepository.findActiveHolderIds(10)).thenReturn(List.of(5));
            when(permissionEvaluator.coversAccessOfAll(List.of(5))).thenReturn(false);

            assertThatThrownBy(() -> service.updateRole(10, new UpdateRoleDto(null, null, RecordStatus.INACTIVE, null)))
                    .isInstanceOf(ForbiddenException.class);
            verify(roleRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a caller can't disable the role that gives them their last global CRUD grants")
        void lastCrudGrants() {
            when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "HEAD_MERL")));
            when(permissionEvaluator.coversAccessOfAll(any())).thenReturn(true);
            when(permissionEvaluator.getAuthority()).thenReturn(globally("USER_READ", "USER_WRITE", "USER_UPDATE", "USER_DELETE"));
            when(grantResolver.resolveAuthorityWithout(eq(CALLER), any())).thenReturn(globally());

            assertThatThrownBy(() -> service.updateRole(10, new UpdateRoleDto(null, null, RecordStatus.INACTIVE, null)))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        @DisplayName("reactivating a role with more access than the caller holds is refused")
        void reactivate() {
            Role off = role(10, "HEAD_MERL");
            off.setStatus(RecordStatus.INACTIVE.name());
            when(roleRepository.findById(10)).thenReturn(Optional.of(off));
            when(permissionEvaluator.coversAccessOfAll(any())).thenReturn(true);
            when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("USER_UPDATE"));
            when(permissionEvaluator.getAuthority()).thenReturn(globally("USER_READ"));

            assertThatThrownBy(() -> service.updateRole(10, new UpdateRoleDto(null, null, RecordStatus.ACTIVE, null)))
                    .isInstanceOf(ForbiddenException.class);
        }

        @Test
        @DisplayName("a role may be assigned in any pillar, so reactivating it needs its codes held for all pillars")
        void reactivateNeedsAllPillars() {
            Role off = role(10, "CASE_OFFICER");
            off.setStatus(RecordStatus.INACTIVE.name());
            when(roleRepository.findById(10)).thenReturn(Optional.of(off));
            when(permissionEvaluator.coversAccessOfAll(any())).thenReturn(true);
            when(userRoleRepository.findActivePermissionCodes(10)).thenReturn(List.of("RECORD_READ"));

            when(permissionEvaluator.getAuthority()).thenReturn(atPillar(1, "RECORD_READ"));
            assertThatThrownBy(() -> service.updateRole(10, new UpdateRoleDto(null, null, RecordStatus.ACTIVE, null)))
                    .isInstanceOf(ForbiddenException.class);

            off.setStatus(RecordStatus.INACTIVE.name());
            when(permissionEvaluator.getAuthority()).thenReturn(globally("RECORD_READ"));
            assertThat(service.updateRole(10, new UpdateRoleDto(null, null, RecordStatus.ACTIVE, null)).getStatus()).isEqualTo("ACTIVE");
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("RolePermissionService")
    class Grants {

        @Mock
        private RolePermissionRepository rolePermissionRepository;
        @Mock
        private RoleRepository roleRepository;
        @Mock
        private PermissionRepository permissionRepository;
        @Mock
        private UserRoleRepository userRoleRepository;
        @Mock
        private PermissionEvaluator permissionEvaluator;
        @Mock
        private GrantResolver grantResolver;
        @Mock
        private AccessAdministrationService accessAdministrationService;
        @Spy
        private RolePermissionMapper rolePermissionMapper;
        @InjectMocks
        private RolePermissionService service;

        @BeforeEach
        void rows() {
            SignedInUser.signIn(CALLER);
            lenient().when(roleRepository.findById(10)).thenReturn(Optional.of(role(10, "CASE_OFFICER")));
            lenient().when(permissionRepository.findById(20)).thenReturn(Optional.of(permission(20, "USER_READ")));
        }

        @Test
        @DisplayName("only supported permissions the caller holds can be granted")
        void holdGlobally() {
            when(permissionEvaluator.getAuthority()).thenReturn(globally());
            assertThatThrownBy(() -> service.grantPermission(new CreateRolePermissionDto(10, 20))).isInstanceOf(ForbiddenException.class);

            when(permissionEvaluator.getAuthority()).thenReturn(globally("USER_READ"));
            assertThat(service.grantPermission(new CreateRolePermissionDto(10, 20)).getPermissionCode()).isEqualTo("USER_READ");
        }

        @Test
        void accessManagePermissionCannotBeGrantedRevokedOrReactivatedThroughApi() {
            when(permissionRepository.findById(20)).thenReturn(Optional.of(permission(20, "ACCESS_MANAGE")));
            when(rolePermissionRepository.findById(30)).thenReturn(Optional.of(grant(30, 10, 20)));
            assertThatThrownBy(() -> service.grantPermission(new CreateRolePermissionDto(10, 20))).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.updateGrant(30, new UpdateStatusDto(RecordStatus.INACTIVE))).isInstanceOf(ForbiddenException.class);
            assertThatThrownBy(() -> service.restoreGrant(30)).isInstanceOf(ForbiddenException.class);
            verify(rolePermissionRepository, never()).saveAndFlush(any());
        }

        @Test
        void superAdministratorCanGrantPermissionsToOtherCanonicalRoles() {
            Role system = role(10, "PILLAR_LEAD");
            system.setSystemRole(true);
            when(roleRepository.findById(10)).thenReturn(Optional.of(system));
            when(accessAdministrationService.isSuperAdministrator()).thenReturn(true);
            when(permissionRepository.findById(20)).thenReturn(Optional.of(permission(20, "ACCESS_MANAGE")));
            when(permissionEvaluator.getAuthority()).thenReturn(globally("ACCESS_MANAGE"));
            assertThat(service.grantPermission(new CreateRolePermissionDto(10, 20)).getPermissionCode()).isEqualTo("ACCESS_MANAGE");
            system.setCode("SYSTEM_SUPER_ADMIN");
            assertThatThrownBy(() -> service.grantPermission(new CreateRolePermissionDto(10, 20))).isInstanceOf(ForbiddenException.class);
        }

        @Test
        void superAdministratorCanRevokeAndRestoreOtherSystemRoleGrants() {
            Role system = role(10, "SYSTEM_ADMIN");
            system.setSystemRole(true);
            when(roleRepository.findById(10)).thenReturn(Optional.of(system));
            when(accessAdministrationService.isSuperAdministrator()).thenReturn(true);
            when(rolePermissionRepository.findById(30)).thenReturn(Optional.of(grant(30, 10, 20)));
            when(permissionEvaluator.coversAccessOfAll(any())).thenReturn(true);
            when(permissionEvaluator.getAuthority()).thenReturn(globally("USER_READ"));
            when(grantResolver.resolveAuthorityWithout(anyInt(), any())).thenReturn(globally("USER_READ"));
            assertThat(service.updateGrant(30, new UpdateStatusDto(RecordStatus.INACTIVE)).getStatus()).isEqualTo("INACTIVE");
            assertThat(service.updateGrant(30, new UpdateStatusDto(RecordStatus.ACTIVE)).getStatus()).isEqualTo("ACTIVE");
        }

        @Test
        @DisplayName("a code held for one pillar only can't be granted to a role, which may be assigned anywhere")
        void grantNeedsAllPillars() {
            when(permissionRepository.findById(21)).thenReturn(Optional.of(permission(21, "RECORD_READ")));
            when(permissionEvaluator.getAuthority()).thenReturn(atPillar(1, "RECORD_READ"));

            assertThatThrownBy(() -> service.grantPermission(new CreateRolePermissionDto(10, 21))).isInstanceOf(ForbiddenException.class);
            verify(rolePermissionRepository, never()).saveAndFlush(any());
        }

        @Test
        @DisplayName("a duplicate grant is 422 DUPLICATE, and system roles can't be changed (403)")
        void duplicateAndSystem() {
            when(rolePermissionRepository.findByRoleIdAndPermissionId(10, 20)).thenReturn(Optional.of(grant(30, 10, 20)));
            assertThatThrownBy(() -> service.grantPermission(new CreateRolePermissionDto(10, 20)))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));

            Role system = role(11, "SYSTEM_ADMIN");
            system.setSystemRole(true);
            when(roleRepository.findById(11)).thenReturn(Optional.of(system));
            assertThatThrownBy(() -> service.grantPermission(new CreateRolePermissionDto(11, 20))).isInstanceOf(ForbiddenException.class);
        }

        @Test
        @DisplayName("a caller can't remove their own last PERMISSION_MANAGE, nor a permission from a role whose holder has more access")
        void removal() {
            when(rolePermissionRepository.findById(30)).thenAnswer(call -> Optional.of(grant(30, 10, 20)));
            when(permissionEvaluator.coversAccessOfAll(any())).thenReturn(false, true);
            when(permissionEvaluator.getAuthority()).thenReturn(globally("USER_READ", "USER_WRITE", "USER_UPDATE", "USER_DELETE"));
            when(grantResolver.resolveAuthorityWithout(anyInt(), any())).thenReturn(globally());

            assertThatThrownBy(() -> service.updateGrant(30, new UpdateStatusDto(RecordStatus.INACTIVE)))
                    .isInstanceOf(ForbiddenException.class).hasMessageContaining("more access");
            assertThatThrownBy(() -> service.updateGrant(30, new UpdateStatusDto(RecordStatus.INACTIVE)))
                    .isInstanceOf(ForbiddenException.class).hasMessageContaining("last user and permission management");
            verify(rolePermissionRepository, never()).saveAndFlush(any(RolePermission.class));
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("PermissionService")
    class Permissions {

        @Mock
        private PermissionRepository permissionRepository;
        @Mock
        private RolePermissionRepository rolePermissionRepository;
        @Mock
        private RoleRepository roleRepository;
        @Mock
        private PermissionEvaluator permissionEvaluator;
        @Spy
        private PermissionMapper permissionMapper;
        @Spy
        private RoleMapper roleMapper;
        @Spy
        private RolePermissionMapper rolePermissionMapper;
        @InjectMocks
        private PermissionService service;

        @Test
        @DisplayName("permission codes are unique ignoring case")
        void duplicateCode() {
            when(permissionRepository.existsByCodeIgnoreCase("USER_READ")).thenReturn(true);

            assertThatThrownBy(() -> service.createPermission(new CreatePermissionDto("USER_READ", "USER", "Read", null)))
                    .isInstanceOfSatisfying(ValidationException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DUPLICATE));
        }

        @Test
        @DisplayName("the matrix includes all permissions and grants for a caller who passes the global HTTP gate")
        void matrix() {
            when(roleRepository.findAll()).thenReturn(List.of(role(10, "CASE_OFFICER")));
            when(permissionRepository.findAll()).thenReturn(List.of(permission(20, "USER_READ")));
            when(rolePermissionRepository.findAll()).thenReturn(List.of(grant(30, 10, 20)));

            PermissionMatrixResponseDto matrix = service.getMatrix();
            assertThat(matrix.roles()).hasSize(1);
            assertThat(matrix.permissions()).extracting(row -> row.getCode()).containsExactly("USER_READ");
            assertThat(matrix.grants()).hasSize(1);
        }
    }
}
