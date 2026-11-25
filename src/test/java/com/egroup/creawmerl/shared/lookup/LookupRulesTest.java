package com.egroup.creawmerl.shared.lookup;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Lookup codes")
class LookupRulesTest {

    @Test
    @DisplayName("are the name in UPPER_SNAKE, without accents or punctuation")
    void upperSnake() {
        assertThat(LookupRules.generateCode("IPV — physical", code -> false)).isEqualTo("IPV_PHYSICAL");
        assertThat(LookupRules.generateCode("  Sexual violence (rape/defilement) ", code -> false)).isEqualTo("SEXUAL_VIOLENCE_RAPE_DEFILEMENT");
        assertThat(LookupRules.generateCode("Café crème", code -> false)).isEqualTo("CAFE_CREME");
        assertThat(LookupRules.generateCode("—", code -> false)).isEqualTo("ITEM");
    }

    @Test
    @DisplayName("get a numeric suffix when taken, and fit the 60-character column")
    void uniqueAndShort() {
        Set<String> taken = Set.of("FGM", "FGM_2");
        assertThat(LookupRules.generateCode("FGM", taken::contains)).isEqualTo("FGM_3");
        assertThat(LookupRules.generateCode("x".repeat(100), code -> false)).hasSize(56);
    }
}
