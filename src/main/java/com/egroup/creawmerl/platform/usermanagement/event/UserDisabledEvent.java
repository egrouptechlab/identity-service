package com.egroup.creawmerl.platform.usermanagement.event;

/** A user was disabled. Published inside the disabling transaction; auth ends their sessions. */
public record UserDisabledEvent(int userId) {
}
