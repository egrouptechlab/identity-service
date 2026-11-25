package com.egroup.creawmerl.platform.security;

import com.egroup.creawmerl.shared.exception.UnauthorizedException;
import com.egroup.creawmerl.shared.util.UserMessages;
import lombok.experimental.UtilityClass;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Reads the signed-in user that {@link HeaderAuthFilter} put on the {@link SecurityContextHolder}.
 * The principal is the user id; it carries no permissions, which are resolved by the usermanagement module.
 */
@UtilityClass
public class CurrentUser {

    /** The signed-in user's id, if any. */
    public Optional<Integer> findId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Integer userId) {
            return Optional.of(userId);
        }
        return Optional.empty();
    }

    /**
     * The signed-in user's id.
     *
     * @throws UnauthorizedException (401) when no one is signed in
     */
    public int requireId() {
        return findId().orElseThrow(() -> new UnauthorizedException(UserMessages.SESSION_ENDED));
    }

    /**
     * The signed-in user's session: their id and session family.
     *
     * @throws UnauthorizedException (401) when no one is signed in
     */
    public AccessSession requireSession() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getDetails() instanceof AccessSession session) {
            return session;
        }
        throw new UnauthorizedException(UserMessages.SESSION_ENDED);
    }
}
