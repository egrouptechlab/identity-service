package com.stride.identity.auth.dto;
import java.util.Set;

/** Role codes and scoped grants resolved for one authenticated principal. */
public record IntrospectionSnapshot(Set<String> roles, UserGrants grants) {}
