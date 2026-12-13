package com.stride.identity.staff;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/** A selectable platform role, including its staff/merchant audience and granted permission codes. */
@Value
@Builder
public class RoleCatalogueResponse {
    String code;
    String name;
    String description;
    String audience;
    List<String> permissions;
}
