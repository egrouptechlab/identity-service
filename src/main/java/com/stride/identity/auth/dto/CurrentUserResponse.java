package com.stride.identity.auth.dto;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/** The signed-in account and its current global permissions for the back office. */
@Value
@Builder
public class CurrentUserResponse {
    User user;
    List<String> roles;
    List<Grant> grants;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    Long organisationId;

    @Value
    @Builder
    public static class User {
        long id;
        String userType;
        String username;
        String firstName;
        String middleName;
        String lastName;
        String email;
        String phoneNumber;
        String status;
        boolean passwordChangeRequired;
    }

    @Value
    public static class Grant {
        String permissionCode;
    }
}
