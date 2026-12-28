package com.stride.identity.platform.accesscontrol;

import jakarta.validation.constraints.NotBlank;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of the roles and permissions editor's grant-permission request: the code to grant. */
@Value
@Builder
@Jacksonized
public class GrantPermissionRequest {
    @NotBlank
    String permissionCode;
}
