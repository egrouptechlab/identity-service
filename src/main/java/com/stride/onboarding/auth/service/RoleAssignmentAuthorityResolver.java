package com.stride.onboarding.auth.service;

import com.stride.onboarding.auth.model.Permission;
import com.stride.onboarding.auth.model.RoleAssignment;
import com.stride.onboarding.shared.dto.AccessSession;
import com.stride.onboarding.shared.security.RequestAuthorityResolver;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import static java.util.stream.Collectors.toUnmodifiableSet;

/**
 * Resolves a signed-in user's permission codes for one request, from
 * {@code role_assignment -> role -> role_permission -> permission}.
 *
 * <p>A platform-wide role always counts. A merchant-scoped role counts only on that merchant's own
 * routes ({@code /merchants/{id}/...}) and only while the user is an active member of it. API
 * clients hold no permissions on these routes.</p>
 */
@Component
@RequiredArgsConstructor
public class RoleAssignmentAuthorityResolver implements RequestAuthorityResolver {

    private static final Pattern MERCHANT_ID_IN_PATH = Pattern.compile("(?:^|/)merchants/(\\d+)(?:/|$)");

    private final ActiveRoleAssignments activeRoleAssignments;

    @Override
    public Collection<String> resolveAuthorityCodesForRequest(final AccessSession session, final HttpServletRequest request) {
        if (!session.isUser()) {
            return List.of();
        }
        long userAccountId = session.principalId();
        Long merchantIdInPath = merchantIdFrom(request.getRequestURI());
        return activeRoleAssignments.forUser(userAccountId).stream()
                .filter(assignment -> appliesToRequest(assignment, merchantIdInPath, userAccountId))
                .flatMap(assignment -> assignment.getRole().getPermissions().stream())
                .map(Permission::getCode)
                .collect(toUnmodifiableSet());
    }

    private boolean appliesToRequest(final RoleAssignment assignment, final Long merchantIdInPath, final long userAccountId) {
        if (ActiveRoleAssignments.isGlobal(assignment)) {
            return true;
        }
        return assignment.getOrganisationId().equals(merchantIdInPath)
                && activeRoleAssignments.isActiveMemberOf(merchantIdInPath, userAccountId);
    }

    /** The {@code 12} in {@code /merchants/12/users}, or {@code null} on any other route. */
    private static Long merchantIdFrom(final String path) {
        Matcher match = MERCHANT_ID_IN_PATH.matcher(path == null ? "" : path);
        return match.find() ? Long.valueOf(match.group(1)) : null;
    }
}
