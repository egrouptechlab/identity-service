package com.stride.identity.auth.dto;

import java.util.List;

/** The signed-in account and its current global permissions for the back office. */
public record CurrentUserResponse(User user, List<String> roles, List<Grant> grants) {
    public record User(long id, String userType, String username, String firstName, String middleName, String lastName,
                       String email, String phoneNumber, String status, boolean passwordChangeRequired) {}

    public record Grant(String permissionCode) {}
}
