package com.stride.identity.staff;

import java.util.List;

/** A selectable platform role, including its staff/merchant audience and granted permission codes. */
public record RoleCatalogueResponse(String code, String name, String description,
                                    String audience, List<String> permissions) {}
