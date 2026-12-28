package com.stride.identity.platform.accesscontrol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.stride.identity.platform.security.AccessSession;
import com.stride.identity.platform.security.PrincipalType;
import com.stride.identity.shared.exception.GlobalExceptionHandler;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Permission gate and delegation for the roles and permissions editor's write routes. Method
 * security is enabled directly here (no full {@code SecurityConfig}, no filter chain, {@code
 * addFilters=false}) so {@code @PreAuthorize} is genuinely enforced by Spring Security's AOP
 * interceptor, while the slice stays as thin as {@code SharedWebTest}'s.
 */
@WebMvcTest(controllers = RoleManagementController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, RoleManagementController.class, RoleManagementControllerTest.MethodSecurityConfig.class})
@DisplayName("RoleManagementController: permission gate and delegation")
class RoleManagementControllerTest {

    /** A minimal application for this slice, so {@code @WebMvcTest} doesn't pick up the real application class. */
    @SpringBootConfiguration
    @EnableAutoConfiguration
    static class TestApplication {}

    /** Turns on {@code @PreAuthorize} enforcement without pulling in the full {@code SecurityConfig}. */
    @EnableMethodSecurity
    static class MethodSecurityConfig {}

    private static final AccessSession ACTOR = new AccessSession(PrincipalType.USER, 7L, "family-1");
    private static final RoleCatalogueResponse ROLE = RoleCatalogueResponse.builder()
            .code("BACKOFFICE_SUPPORT_AGENT")
            .name("Support agent")
            .description(null)
            .audience("STAFF")
            .permissions(List.of())
            .locked(false)
            .updatedAt(Instant.parse("2026-12-28T09:00:00Z"))
            .build();

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RoleService roleService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateWithout() {
        authenticate();
    }

    private void authenticateWith(String authority) {
        authenticate(authority);
    }

    private void authenticate(String... authorities) {
        var granted = Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(ACTOR, null, granted));
    }

    // --- POST /roles -> createRole ---

    @Test
    @DisplayName("POST /roles without backoffice.role.manage -> 403, service never called")
    void createRequiresPermission() throws Exception {
        authenticateWithout();

        mvc.perform(post("/roles").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"BACKOFFICE_SUPPORT_AGENT\",\"name\":\"Support agent\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("POST /roles with backoffice.role.manage -> delegates to RoleService.createRole")
    void createDelegates() throws Exception {
        authenticateWith(Permissions.ROLE_MANAGE);
        when(roleService.createRole(any(CreateRoleRequest.class), eq(ACTOR))).thenReturn(ROLE);

        mvc.perform(post("/roles").contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"BACKOFFICE_SUPPORT_AGENT\",\"name\":\"Support agent\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("BACKOFFICE_SUPPORT_AGENT"));

        ArgumentCaptor<CreateRoleRequest> captor = ArgumentCaptor.forClass(CreateRoleRequest.class);
        verify(roleService).createRole(captor.capture(), eq(ACTOR));
        assertThat(captor.getValue().getCode()).isEqualTo("BACKOFFICE_SUPPORT_AGENT");
        assertThat(captor.getValue().getName()).isEqualTo("Support agent");
    }

    // --- PATCH /roles/{code} -> updateRole ---

    @Test
    @DisplayName("PATCH /roles/{code} without backoffice.role.manage -> 403, service never called")
    void updateRequiresPermission() throws Exception {
        authenticateWithout();

        mvc.perform(patch("/roles/BACKOFFICE_SUPPORT_AGENT").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Support agent\",\"updatedAt\":\"2026-12-28T09:00:00Z\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("PATCH /roles/{code} with backoffice.role.manage -> delegates to RoleService.updateRole")
    void updateDelegates() throws Exception {
        authenticateWith(Permissions.ROLE_MANAGE);
        when(roleService.updateRole(eq("BACKOFFICE_SUPPORT_AGENT"), any(UpdateRoleRequest.class), eq(ACTOR))).thenReturn(ROLE);

        mvc.perform(patch("/roles/BACKOFFICE_SUPPORT_AGENT").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Support agent\",\"updatedAt\":\"2026-12-28T09:00:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("BACKOFFICE_SUPPORT_AGENT"));

        ArgumentCaptor<UpdateRoleRequest> captor = ArgumentCaptor.forClass(UpdateRoleRequest.class);
        verify(roleService).updateRole(eq("BACKOFFICE_SUPPORT_AGENT"), captor.capture(), eq(ACTOR));
        assertThat(captor.getValue().getName()).isEqualTo("Support agent");
        assertThat(captor.getValue().getUpdatedAt()).isEqualTo(Instant.parse("2026-12-28T09:00:00Z"));
    }

    // --- POST /roles/{code}/permissions -> grantPermission ---

    @Test
    @DisplayName("POST /roles/{code}/permissions without backoffice.role.manage -> 403, service never called")
    void grantRequiresPermission() throws Exception {
        authenticateWithout();

        mvc.perform(post("/roles/BACKOFFICE_SUPPORT_AGENT/permissions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"permissionCode\":\"backoffice.merchant.view\"}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("POST /roles/{code}/permissions with backoffice.role.manage -> delegates to RoleService.grantPermission, 201")
    void grantDelegates() throws Exception {
        authenticateWith(Permissions.ROLE_MANAGE);
        when(roleService.grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", ACTOR)).thenReturn(ROLE);

        mvc.perform(post("/roles/BACKOFFICE_SUPPORT_AGENT/permissions").contentType(MediaType.APPLICATION_JSON)
                .content("{\"permissionCode\":\"backoffice.merchant.view\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("BACKOFFICE_SUPPORT_AGENT"));

        verify(roleService).grantPermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", ACTOR);
    }

    // --- DELETE /roles/{code}/permissions/{permissionCode} -> revokePermission ---

    @Test
    @DisplayName("DELETE /roles/{code}/permissions/{permissionCode} without backoffice.role.manage -> 403, service never called")
    void revokeRequiresPermission() throws Exception {
        authenticateWithout();

        mvc.perform(delete("/roles/BACKOFFICE_SUPPORT_AGENT/permissions/backoffice.merchant.view"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(roleService);
    }

    @Test
    @DisplayName("DELETE /roles/{code}/permissions/{permissionCode} with backoffice.role.manage -> delegates to RoleService.revokePermission")
    void revokeDelegates() throws Exception {
        authenticateWith(Permissions.ROLE_MANAGE);
        when(roleService.revokePermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", ACTOR)).thenReturn(ROLE);

        mvc.perform(delete("/roles/BACKOFFICE_SUPPORT_AGENT/permissions/backoffice.merchant.view"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value("BACKOFFICE_SUPPORT_AGENT"));

        verify(roleService).revokePermission("BACKOFFICE_SUPPORT_AGENT", "backoffice.merchant.view", ACTOR);
    }
}
