package com.egroup.creawmerl.platform.usermanagement.service.access;

import com.egroup.creawmerl.platform.usermanagement.dto.GrantResponseDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** A user's grants: each code with the pillars its assignments give it. */
@DisplayName("Authority: grants held per pillar")
class AuthorityTest {

    private static final int VAWG = 1;
    private static final int WEE = 2;

    private static Authority grants(final GrantResponseDto... grants) {
        return new Authority(List.of(grants));
    }

    private static GrantResponseDto grant(final String code, final Integer pillarId) {
        return new GrantResponseDto(code, pillarId);
    }

    @Test
    @DisplayName("a one-pillar grant holds for that pillar only; an all-pillar grant holds everywhere")
    void scope() {
        Authority authority = grants(grant("RECORD_READ", VAWG), grant("USER_READ", null));

        assertThat(authority.holds("RECORD_READ", VAWG)).isTrue();
        assertThat(authority.holds("RECORD_READ", WEE)).isFalse();
        assertThat(authority.holds("USER_READ", WEE)).isTrue();
        assertThat(authority.holds("RECORD_READ")).isTrue();
        assertThat(authority.holds("REPORT_READ")).isFalse();
        assertThat(authority.findPillarsWith("REPORT_READ").isEmpty()).isTrue();
    }

    @Test
    @DisplayName("assignments of the same code add up, and an all-pillar one absorbs the rest")
    void merge() {
        assertThat(grants(grant("RECORD_READ", VAWG), grant("RECORD_READ", WEE)).findPillarsWith("RECORD_READ"))
                .isEqualTo(new PillarScope(false, Set.of(VAWG, WEE)));
        assertThat(grants(grant("RECORD_READ", VAWG), grant("RECORD_READ", null)).findPillarsWith("RECORD_READ"))
                .isEqualTo(PillarScope.ALL);
    }

    @Test
    @DisplayName("user, reference and audit codes count only from an all-pillar assignment")
    void allPillarAreas() {
        Authority authority = grants(grant("USER_UPDATE", VAWG), grant("AUDIT_READ", VAWG),
                grant("ACCESS_MANAGE", VAWG), grant("MASTER_DATA_WRITE", null));

        assertThat(authority.holds("USER_UPDATE")).isFalse();
        assertThat(authority.holds("AUDIT_READ")).isFalse();
        assertThat(authority.holds("ACCESS_MANAGE")).isFalse();
        assertThat(grants(grant("ACCESS_MANAGE", null)).holds("ACCESS_MANAGE")).isTrue();
        assertThat(authority.holds("MASTER_DATA_WRITE", WEE)).isTrue();
    }

    @Test
    @DisplayName("covering a grant needs the same pillar, or all pillars; an all-pillar grant needs an all-pillar one")
    void covers() {
        Authority vawgOnly = grants(grant("RECORD_READ", VAWG));
        Authority everywhere = grants(grant("RECORD_READ", null));

        assertThat(vawgOnly.coversGrants(List.of(grant("RECORD_READ", VAWG)))).isTrue();
        assertThat(vawgOnly.coversGrants(List.of(grant("RECORD_READ", WEE)))).isFalse();
        assertThat(vawgOnly.coversGrants(List.of(grant("RECORD_READ", null)))).isFalse();
        assertThat(everywhere.coversGrants(List.of(grant("RECORD_READ", null), grant("RECORD_READ", WEE)))).isTrue();
    }
}
