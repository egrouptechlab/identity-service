package com.stride.identity.platform.accesscontrol;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import lombok.Builder;
import lombok.Value;
import lombok.extern.jackson.Jacksonized;

/**
 * Body of the roles and permissions editor's edit-role request: a new {@code name}/{@code
 * description} for a non-locked role. {@code updatedAt} is the value the caller loaded; a stale
 * value is refused (see {@code RowVersions}), not silently overwritten.
 */
@Value
@Builder
@Jacksonized
public class UpdateRoleRequest {
    @NotBlank
    @Size(max = 120)
    String name;
    @Size(max = 255)
    String description;
    @NotNull
    Instant updatedAt;
}
