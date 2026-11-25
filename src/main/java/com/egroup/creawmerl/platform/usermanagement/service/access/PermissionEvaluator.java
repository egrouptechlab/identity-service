package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.shared.exception.ForbiddenException;
import com.egroup.creawmerl.shared.exception.NotFoundException;
import com.egroup.creawmerl.platform.security.CurrentUser;
import com.egroup.creawmerl.shared.security.PermissionCode;
import com.egroup.creawmerl.shared.security.RequestAuthorityResolver;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Collection;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * The caller's grants: the codes the route check needs, the per-pillar checks and pillar lists
 * services use to narrow rows, and the admin safeguards. Grants are read from the database once
 * per request and kept for that request.
 */
@Service
@RequiredArgsConstructor
public class PermissionEvaluator implements RequestAuthorityResolver {

    private static final String CACHE_ATTRIBUTE = PermissionEvaluator.class.getName() + ".authority.";

    private final GrantResolver grantResolver;

    /** Whether the caller holds the code for any pillar. */
    public boolean holdsAnywhere(final PermissionCode code) {
        return getAuthority().holds(code.name());
    }

    /**
     * Requires the code for a row's pillar: 403 when the caller holds it nowhere, 404 when only for
     * other pillars, so another pillar's row stays invisible.
     */
    public void require(final PermissionCode code, final int pillarId) {
        if (holds(code, pillarId)) {
            return;
        }
        if (holdsAnywhere(code)) {
            throw new NotFoundException(UserMessages.NOT_FOUND);
        }
        throw new ForbiddenException(UserMessages.NO_PERMISSION);
    }

    /** Whether the caller holds the code for this pillar. */
    public boolean holds(final PermissionCode code, final int pillarId) {
        return getAuthority().holds(code.name(), pillarId);
    }

    /** The pillars the caller holds the code for, to narrow lists and lookups. */
    public PillarScope findPillarsWith(final PermissionCode code) {
        return getAuthority().findPillarsWith(code.name());
    }

    /** The caller's grants, read once per request and cached on it; read afresh outside a request. */
    public Authority getAuthority() {
        int userId = CurrentUser.requireId();
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return grantResolver.resolveAuthority(userId);
        }
        return resolveForRequest(userId, attributes.getRequest());
    }

    /** Shared by the authentication filter and domain safeguards; no cross-request grant cache. */
    public Authority resolveForRequest(final int userId, final HttpServletRequest request) {
        String key = CACHE_ATTRIBUTE + userId;
        Authority cached = (Authority) request.getAttribute(key);
        if (cached == null) {
            cached = grantResolver.resolveAuthority(userId);
            request.setAttribute(key, cached);
        }
        return cached;
    }

    @Override
    public Collection<String> resolveAuthorityCodesForRequest(final int userId, final HttpServletRequest request) {
        return resolveForRequest(userId, request).codes();
    }

    @Override
    public boolean holdsForPillar(final int userId, final HttpServletRequest request, final PermissionCode code, final int pillarId) {
        return resolveForRequest(userId, request).holds(code.name(), pillarId);
    }

    /**
     * Whether the caller holds at least everything {@code userId} holds (or would hold, if active).
     * The safeguard behind every admin change that could hand out or take away more than the caller
     * holds: granting, reactivating, disabling, revoking, and changing sign-in details.
     *
     * <p>Call it before applying a change: it reads the database, and Hibernate flushes pending
     * changes before a query, so asking afterward would measure the target without the very access
     * being removed.</p>
     */
    public boolean coversAccessOf(final int userId) {
        return getAuthority().coversGrants(grantResolver.resolveAuthorityIgnoringStatus(userId).toGrants());
    }

    /** {@link #coversAccessOf} for every user in {@code userIds}. */
    public boolean coversAccessOfAll(final Collection<Integer> userIds) {
        return userIds.stream().allMatch(this::coversAccessOf);
    }

}
