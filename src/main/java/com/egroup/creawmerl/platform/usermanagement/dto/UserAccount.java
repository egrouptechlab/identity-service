package com.egroup.creawmerl.platform.usermanagement.dto;

import com.egroup.creawmerl.platform.usermanagement.model.UserStatus;

/**
 * A sign-in view of an account. {@code passwordHash} is for {@code PasswordEncoder.matches}
 * only; {@link #toString()} leaves it and the contact details out.
 */
public record UserAccount(Integer id, String username, String email, String phoneNumber, String passwordHash,
        String status, boolean deleted) {

    /** Active and not deleted: the only accounts that can sign in. */
    public boolean canSignIn() {
        return !deleted && UserStatus.ACTIVE.name().equals(status);
    }

    /** Active or invited, and not deleted: the accounts that can set a password with a code. */
    public boolean canResetPassword() {
        return !deleted && (UserStatus.ACTIVE.name().equals(status) || UserStatus.INVITED.name().equals(status));
    }

    @Override
    public String toString() {
        return "UserAccount[id=%d, status=%s, deleted=%s]".formatted(id, status, deleted);
    }
}
