package com.stride.identity.user.dto;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A selectable platform role with the permission codes it grants. {@code audience} is {@code STAFF}
 * for a back-office role or {@code MERCHANT} for a merchant role (values the portal reads).
 */
@Value
@Builder
public class RoleCatalogueResponse {
    String code;
    String name;
    String description;
    String audience;
    List<String> permissions;
}
