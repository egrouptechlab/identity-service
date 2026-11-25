package com.egroup.creawmerl.platform.usermanagement.service.user;

import com.egroup.creawmerl.support.SignedInUser;
import com.egroup.creawmerl.shared.dto.FiltersDto;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.model.RecordStatus;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.platform.usermanagement.service.access.Authority;
import com.egroup.creawmerl.platform.usermanagement.dto.ProfileResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.UserListItemResponseDto;
import com.egroup.creawmerl.platform.usermanagement.mapper.RoleMapper;
import com.egroup.creawmerl.platform.usermanagement.mapper.UserMapper;
import com.egroup.creawmerl.platform.usermanagement.model.User;
import com.egroup.creawmerl.platform.usermanagement.model.UserRole;
import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;
import com.egroup.creawmerl.platform.usermanagement.repository.PermissionRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.RoleRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRepository;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import com.egroup.creawmerl.platform.usermanagement.service.access.GrantResolver;
import com.egroup.creawmerl.platform.usermanagement.service.access.PermissionEvaluator;
import com.egroup.creawmerl.platform.usermanagement.service.access.PillarDirectory;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.egroup.creawmerl.platform.usermanagement.AccessRows.assignment;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.globally;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.role;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Reading users: the admin list and the signed-in user's own profile. */
@DisplayName("User queries")
class UserQueriesTest {

    @Nested
    @ExtendWith({MockitoExtension.class, SignedInUser.class})
    @DisplayName("UserQueryService")
    class Listing {

        @Mock
        private UserRepository userRepository;
        @Mock
        private UserRoleRepository userRoleRepository;
        @Mock
        private RoleRepository roleRepository;
        @Mock
        private PermissionRepository permissionRepository;
        @Mock
        private PillarDirectory pillarDirectory;
        @Mock
        private PermissionEvaluator permissionEvaluator;
        @Spy
        private UserMapper userMapper;
        @Spy
        private RoleMapper roleMapper;
        @InjectMocks
        private UserQueryService service;

        @Test
        @DisplayName("rows carry role and scope names, count only active assignments, mask other people's contacts and never the password")
        void list() throws Exception {
            SignedInUser.signIn(1);
            User admin = user(1, "grace.admin");
            User officer = user(2, "cynthia.officer");
            when(userRepository.findWithFilters(any(), any())).thenReturn(new PageImpl<>(List.of(admin, officer)));
            UserRole retired = assignment(7, 2, 11, null);
            retired.setStatus(RecordStatus.INACTIVE.name());
            when(userRoleRepository.findByUserIdInAndDeletedFalse(List.of(1, 2)))
                    .thenReturn(List.of(assignment(5, 1, 10, null), assignment(6, 2, 11, 1), retired));
            when(roleRepository.findAll()).thenReturn(List.of(role(10, "HEAD_MERL"), role(11, "CASE_OFFICER")));
            when(pillarDirectory.findNamesById()).thenReturn(Map.of(1, "VAWG pillar"));

            List<UserListItemResponseDto> rows = service.listUsers(new FiltersDto(null, null, null, null)).items();

            assertThat(rows.get(0).getScopeNames()).isEqualTo("All pillars");
            assertThat(rows.get(0).getEmail()).isEqualTo("grace.admin@creaw.org");
            assertThat(rows.get(1).getRoleNames()).isEqualTo("Case officer");
            assertThat(rows.get(1).getScopeNames()).isEqualTo("VAWG pillar");
            assertThat(rows.get(1).getActiveRoleCount()).isEqualTo(1);
            assertThat(rows.get(1).getEmail()).isEqualTo("cy*****@creaw.org");
            assertThat(rows.get(1).getPhoneNumber()).isEqualTo("0711***344");
            assertThat(new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(rows)).doesNotContain("password_hash", "password-hash");
        }
    }

    @Nested
    @ExtendWith(MockitoExtension.class)
    @DisplayName("UserAccountService and ProfileService")
    class Accounts {

        @Mock
        private UserRepository userRepository;
        @Mock
        private GrantResolver grantResolver;
        @Mock
        private PermissionEvaluator permissionEvaluator;
        @Spy
        private UserMapper userMapper;
        @InjectMocks
        private UserAccountService service;
        @InjectMocks
        private ProfileService profileService;

        @Test
        @DisplayName("/auth/me: the own row unmasked, grants with their pillar, and role names")
        void profile() {
            when(userRepository.findById(2)).thenReturn(Optional.of(user(2, "cynthia.officer")));
            when(grantResolver.resolveAuthority(2)).thenReturn(new Authority(List.of(
                    new GrantResponseDto("USER_READ", null), new GrantResponseDto("RECORD_READ", 1), new GrantResponseDto("RECORD_READ", 3))));
            when(grantResolver.findRoleNames(2)).thenReturn(List.of("Case officer"));

            ProfileResponseDto profile = profileService.getProfile(2);

            assertThat(profile.user().getEmail()).isEqualTo("cynthia.officer@creaw.org");
            assertThat(profile.grants()).containsExactly(
                    new GrantResponseDto("RECORD_READ", 1),
                    new GrantResponseDto("RECORD_READ", 3),
                    new GrantResponseDto("USER_READ", null));
            assertThat(profile.roles()).containsExactly("Case officer");
        }

        @Test
        @DisplayName("a user with no active grants gets 403")
        void noGrants() {
            when(userRepository.findById(2)).thenReturn(Optional.of(user(2, "cynthia.officer")));
            when(grantResolver.resolveAuthority(2)).thenReturn(globally());

            assertThatThrownBy(() -> profileService.getProfile(2)).isInstanceOf(ForbiddenException.class);
        }

        @Test
        @DisplayName("setting a password stores the hash, clears the change flag and makes an invited user active")
        void changePassword() {
            User invited = user(2, "mary.njoroge");
            invited.setStatus(UserStatus.INVITED.name());
            invited.setPasswordChangeRequired(true);
            when(userRepository.findById(2)).thenReturn(Optional.of(invited));

            service.changePassword(2, "new-hash");

            assertThat(invited.getPasswordHash()).isEqualTo("new-hash");
            assertThat(invited.isPasswordChangeRequired()).isFalse();
            assertThat(invited.getStatus()).isEqualTo(RecordStatus.ACTIVE.name());
        }
    }
}
