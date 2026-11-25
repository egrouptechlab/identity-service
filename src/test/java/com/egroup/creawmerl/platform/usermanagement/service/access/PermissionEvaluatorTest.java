package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static com.egroup.creawmerl.platform.usermanagement.AccessRows.atPillar;
import static com.egroup.creawmerl.platform.usermanagement.AccessRows.globally;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PermissionEvaluator: global CRUD grants and request freshness")
class PermissionEvaluatorTest {

    @Mock
    private GrantResolver grantResolver;
    @InjectMocks
    private PermissionEvaluator evaluator;

    private void signIn(final int userId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    @DisplayName("an all-pillar grant is held anywhere and covers every pillar; an unknown code is refused")
    void globalGrants() {
        signIn(4);
        when(grantResolver.resolveAuthority(4)).thenReturn(globally("USER_READ", "USER_WRITE", "USER_UPDATE", "USER_DELETE"));

        assertThat(evaluator.holdsAnywhere(PermissionCode.USER_READ)).isTrue();
        assertThat(evaluator.holdsAnywhere(PermissionCode.USER_DELETE)).isTrue();
        assertThat(evaluator.holdsAnywhere(PermissionCode.AUDIT_READ)).isFalse();
        assertThatCode(() -> evaluator.require(PermissionCode.USER_UPDATE, 3)).doesNotThrowAnyException();
        assertThatThrownBy(() -> evaluator.require(PermissionCode.AUDIT_READ, 3)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("a one-pillar grant passes for its pillar only: another pillar's row is a 404, a code held nowhere a 403")
    void pillarScope() {
        signIn(4);
        when(grantResolver.resolveAuthority(4)).thenReturn(atPillar(1, "RECORD_READ"));

        assertThatCode(() -> evaluator.require(PermissionCode.RECORD_READ, 1)).doesNotThrowAnyException();
        assertThatThrownBy(() -> evaluator.require(PermissionCode.RECORD_READ, 2)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> evaluator.require(PermissionCode.RECORD_WRITE, 1)).isInstanceOf(ForbiddenException.class);
        assertThat(evaluator.holdsAnywhere(PermissionCode.RECORD_READ)).isTrue();
        assertThat(evaluator.findPillarsWith(PermissionCode.RECORD_READ)).isEqualTo(new PillarScope(false, java.util.Set.of(1)));
    }

    @Test
    @DisplayName("grants are read once per request and again on the next one, so a change applies at once")
    void freshPerRequest() {
        signIn(4);
        when(grantResolver.resolveAuthority(4)).thenReturn(globally("USER_READ"), globally());

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertThat(evaluator.holdsAnywhere(PermissionCode.USER_READ)).isTrue();
        assertThat(evaluator.holdsAnywhere(PermissionCode.USER_READ)).isTrue();

        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));
        assertThat(evaluator.holdsAnywhere(PermissionCode.USER_READ)).isFalse();
        verify(grantResolver, times(2)).resolveAuthority(4);
    }

    @Test
    @DisplayName("comparing access: the caller must hold every grant the other user holds, or would hold if active")
    void coversAccessOf() {
        signIn(4);
        when(grantResolver.resolveAuthority(4)).thenReturn(globally("USER_READ", "USER_UPDATE"));
        when(grantResolver.resolveAuthorityIgnoringStatus(8)).thenReturn(globally("USER_READ"));
        when(grantResolver.resolveAuthorityIgnoringStatus(9)).thenReturn(globally("USER_DELETE"));

        assertThat(evaluator.coversAccessOf(8)).isTrue();
        assertThat(evaluator.coversAccessOf(9)).isFalse();
    }

    @Test
    @DisplayName("no signed-in user → 401")
    void signedOut() {
        assertThatThrownBy(() -> evaluator.holdsAnywhere(PermissionCode.USER_UPDATE)).isInstanceOf(UnauthorizedException.class);
    }
}
