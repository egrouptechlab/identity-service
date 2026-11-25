package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.platform.usermanagement.dto.GrantRow;
import com.egroup.creawmerl.platform.usermanagement.dto.RoleAssignmentRow;
import com.egroup.creawmerl.platform.usermanagement.repository.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Resolves a user's effective grants (code and pillar) and role names from the current database state.
 * {@link PermissionEvaluator} keeps a user's own grants for the rest of the request.
 *
 * <p>A grant counts only when the user is active and every link is active and not deleted
 * ({@code user_role → role → role_permission → permission}). Each grant is held for its
 * assignment's pillar, or for all pillars when the assignment names none.</p>
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GrantResolver {

    private final UserRoleRepository userRoleRepository;

    /** What an active user holds now; nothing for an inactive or deleted user. */
    public Authority resolveAuthority(final int userId) {
        return toAuthority(userRoleRepository.findGrantRowsOfActiveUser(userId));
    }

    /**
     * What the user would hold if they were active, ignoring their own status: used before
     * reactivating an account, to check its grants don't exceed the caller's.
     */
    public Authority resolveAuthorityIgnoringStatus(final int userId) {
        return toAuthority(userRoleRepository.findGrantRowsIgnoringUserStatus(userId));
    }

    /** What an active user would hold without the grant rows {@code excluded} matches. */
    public Authority resolveAuthorityWithout(final int userId, final Predicate<GrantRow> excluded) {
        return toAuthority(userRoleRepository.findGrantRowsOfActiveUser(userId).stream().filter(excluded.negate()).toList());
    }

    /** Distinct names of the user's active roles on active assignments, sorted. */
    public List<String> findRoleNames(final int userId) {
        List<RoleAssignmentRow> assignments = userRoleRepository.findActiveRoleAssignments(userId);
        return assignments.stream()
                .map(RoleAssignmentRow::roleName)
                .distinct()
                .sorted()
                .toList();
    }

    private Authority toAuthority(final List<GrantRow> rows) {
        return new Authority(rows.stream()
                .map(row -> new GrantResponseDto(row.permissionCode(), row.pillarId()))
                .toList());
    }
}
