package com.egroup.creawmerl.platform.usermanagement.event;

/**
 * A user was created and has to set a password. Published inside the creating transaction; auth
 * stores the invitation code and sends it.
 */
public record UserInvitedEvent(int userId, String email, String phoneNumber) {
}
