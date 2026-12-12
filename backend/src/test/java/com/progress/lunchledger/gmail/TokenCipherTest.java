package com.progress.lunchledger.gmail;

import com.progress.lunchledger.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenCipherTest {

    private static TokenCipher cipher(String key) {
        return new TokenCipher(new AppProperties(null, null, null, null, null, null, null, null,
                new AppProperties.Gmail(key, false, BigDecimal.TEN), null));
    }

    @Test
    void roundTripsAndNeverStoresPlainText() {
        TokenCipher c = cipher("a-secret");
        String stored = c.encrypt("1//refresh-token", 7);

        assertThat(stored).startsWith("v1:").doesNotContain("refresh-token");
        assertThat(c.decrypt(stored, 7)).isEqualTo("1//refresh-token");
        assertThat(c.encrypt("1//refresh-token", 7)).isNotEqualTo(stored); // random IV each time
    }

    @Test
    void tokenIsBoundToItsUser() {
        TokenCipher c = cipher("a-secret");
        String stored = c.encrypt("1//refresh-token", 7);

        assertThatThrownBy(() -> c.decrypt(stored, 8)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anotherKeyCannotDecrypt() {
        String stored = cipher("a-secret").encrypt("1//refresh-token", 7);

        assertThatThrownBy(() -> cipher("other-secret").decrypt(stored, 7)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void withoutAKeyTheFeatureIsOff() {
        TokenCipher c = cipher(" ");

        assertThat(c.isConfigured()).isFalse();
        assertThatThrownBy(() -> c.encrypt("x", 1)).isInstanceOf(IllegalStateException.class);
    }
}
