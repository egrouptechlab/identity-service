package com.stride.identity.platform.accesscontrol;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/** Body of the roles and permissions editor's create-role request: a new role with no permissions yet. */
@Value
@Builder
@Jacksonized
public class CreateRoleRequest {
    @NotBlank
    @Pattern(regexp = "[A-Z][A-Z0-9_]{0,39}", message = "Use upper-snake-case, up to 40 characters, e.g. BACKOFFICE_SUPPORT_AGENT.")
    String code;
    @NotBlank
    @Size(max = 120)
    String name;
    @Size(max = 255)
    String description;
}
