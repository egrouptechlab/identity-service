package com.egroup.creawmerl.platform.usermanagement.service.access;

import java.util.HashSet;
import java.util.Set;

/** The pillars a permission is held for: all of them ({@code user_role.pillar_id} null), or some. */
public record PillarScope(boolean all, Set<Integer> pillarIds) {

    public static final PillarScope NONE = new PillarScope(false, Set.of());
    public static final PillarScope ALL = new PillarScope(true, Set.of());

    public PillarScope {
        pillarIds = Set.copyOf(pillarIds);
    }

    /** One assignment's scope: all pillars when it names none. */
    static PillarScope of(final Integer pillarId) {
        return pillarId == null ? ALL : new PillarScope(false, Set.of(pillarId));
    }

    /** Both scopes together. */
    PillarScope plus(final PillarScope other) {
        if (all || other.all) {
            return ALL;
        }
        Set<Integer> union = new HashSet<>(pillarIds);
        union.addAll(other.pillarIds);
        return new PillarScope(false, union);
    }

    public boolean includes(final int pillarId) {
        return all || pillarIds.contains(pillarId);
    }

    public boolean isEmpty() {
        return !all && pillarIds.isEmpty();
    }
}
