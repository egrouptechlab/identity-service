package com.egroup.creawmerl.support;

import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

/**
 * Signs a user in for a service test, the way HeaderAuthFilter does: the user id is the principal
 * that {@code CurrentUser} reads. Register it with {@code @ExtendWith(SignedInUser.class)} so the
 * context is cleared after each test.
 */
public final class SignedInUser implements AfterEachCallback {

    public static void signIn(final int userId) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(userId, null, List.of()));
    }

    @Override
    public void afterEach(final ExtensionContext context) {
        SecurityContextHolder.clearContext();
    }
}
