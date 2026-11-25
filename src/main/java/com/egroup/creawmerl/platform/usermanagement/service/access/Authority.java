package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import com.egroup.creawmerl.shared.security.PermissionCode;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Resolves effective permission scopes from role assignments. Unknown codes and pillar-scoped
 * assignments of all-pillar permissions are ignored.
 */
public class Authority {

    private final Map<String, PillarScope> scopes;

    public Authority(final Collection<GrantResponseDto> grants) {
        Map<String, PillarScope> byCode = new HashMap<>();
        grants.stream().filter(Authority::counts)
                .forEach(grant -> byCode.merge(grant.permissionCode(), PillarScope.of(grant.pillarId()), PillarScope::plus));
        scopes = Map.copyOf(byCode);
    }

    private static boolean counts(final GrantResponseDto grant) {
        return PermissionCode.find(grant.permissionCode())
                .filter(code -> code.area().isPerPillar() || grant.pillarId() == null)
                .isPresent();
    }

    /** Whether the code is held for any pillar. */
    public boolean holds(final String code) {
        return scopes.containsKey(code);
    }

    /** Whether the code is held for this pillar, directly or through an all-pillar assignment. */
    public boolean holds(final String code, final int pillarId) {
        return findPillarsWith(code).includes(pillarId);
    }

    /** The pillars the code is held for; {@link PillarScope#NONE} when it isn't held. */
    public PillarScope findPillarsWith(final String code) {
        return scopes.getOrDefault(code, PillarScope.NONE);
    }

    /** Every code held, in any scope. */
    public Set<String> codes() {
        return scopes.keySet();
    }

    /** Whether every code is held, in any scope. */
    public boolean coversAll(final Collection<String> requested) {
        return requested.stream().allMatch(this::holds);
    }

    /** Whether each grant is held at least as widely: an all-pillar grant needs an all-pillar one. */
    public boolean coversGrants(final Collection<GrantResponseDto> grants) {
        return grants.stream().allMatch(grant -> grant.pillarId() == null
                ? findPillarsWith(grant.permissionCode()).all()
                : holds(grant.permissionCode(), grant.pillarId()));
    }

    /** One grant per code and pillar, by code; an all-pillar code is one grant with no pillar. */
    public List<GrantResponseDto> toGrants() {
        return scopes.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .flatMap(entry -> toGrants(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static Stream<GrantResponseDto> toGrants(final String code, final PillarScope scope) {
        if (scope.all()) {
            return Stream.of(new GrantResponseDto(code, null));
        }
        return scope.pillarIds().stream().sorted(Comparator.naturalOrder()).map(pillarId -> new GrantResponseDto(code, pillarId));
    }
}
