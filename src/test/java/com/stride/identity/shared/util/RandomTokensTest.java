package com.stride.identity.shared.util;

import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RandomTokensTest {

    @Test
    void generatedPasswordHasRequestedLengthFromAnUnambiguousCharset() {
        String password = RandomTokens.password(16);

        assertThat(password).hasSize(16);
        assertThat(password).matches("[A-Za-z0-9!@#%]+");
        assertThat(password).doesNotContainPattern("[0O1lI]");
    }

    @Test
    void generatedPasswordsAreNotRepeats() {
        long distinct = IntStream.range(0, 50).mapToObj(ignored -> RandomTokens.password(16)).distinct().count();

        assertThat(distinct).isEqualTo(50);
    }
}
