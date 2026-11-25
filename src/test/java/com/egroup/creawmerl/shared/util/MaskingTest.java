package com.egroup.creawmerl.shared.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Masking: other people's contacts and ID numbers")
class MaskingTest {

    @Test
    @DisplayName("phones hide only the three digits before the last three")
    void phone() {
        assertThat(Masking.maskPhone("0711203344")).isEqualTo("0711***344");
        assertThat(Masking.maskPhone("+254 711 203 344")).isEqualTo("+254711***344");
        assertThat(Masking.maskPhone("12345")).isEqualTo("***");
        assertThat(Masking.maskPhone(null)).isNull();
    }

    @Test
    @DisplayName("emails keep two characters of the name and the domain, hiding the name's length")
    void email() {
        assertThat(Masking.maskEmail("judy.mwangi@creaw.org")).isEqualTo("ju*****@creaw.org");
        assertThat(Masking.maskEmail("jo@creaw.org")).isEqualTo("j*****@creaw.org");
    }

    @Test
    @DisplayName("ID numbers hide only the three characters before the last three")
    void idNumber() {
        assertThat(Masking.maskIdNumber("30123456")).isEqualTo("30***456");
        assertThat(Masking.maskIdNumber("A1234567890")).isEqualTo("A1234***890");
        assertThat(Masking.maskIdNumber("12")).isEqualTo("***");
        assertThat(Masking.maskIdNumber(" ")).isNull();
    }
}
