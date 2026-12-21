package com.stride.identity.auth.model;

import java.util.Set;
import lombok.Value;

/** Role codes and scoped grants resolved for one authenticated principal. */
@Value
public class SessionGrants {
    Set<String> roles;
    UserGrants grants;
}
