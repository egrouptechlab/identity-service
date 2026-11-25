package com.egroup.creawmerl.shared.security;

import java.util.Optional;

/** Finds the pillar a route names, such as {@code /pillars/vawg/…} or {@code /pillars/1/…}. */
public interface PillarIdResolver {

    /** The id of the active pillar with this code (any case) or id; empty when there is none. */
    Optional<Integer> findActivePillarId(String codeOrId);
}
