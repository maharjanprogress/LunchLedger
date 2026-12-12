package com.progress.lunchledger.auth.code;

import com.progress.lunchledger.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CodeHasherTest {

    private static CodeHasher hasher(String secret) {
        return new CodeHasher(new AppProperties(null, null, null, new AppProperties.Jwt(secret, 72), null, null, null, null, null, null));
    }

    private final CodeHasher hasher = hasher("secret-a");

    @Test
    void codesAreSixDigits() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            String code = hasher.newCode();
            assertThat(code).matches("\\d{6}");
            seen.add(code);
        }
        assertThat(seen.size()).isGreaterThan(190);
    }

    @Test
    void theHashIsBoundToPurposeAddressAndSecret() {
        String h = hasher.hash(EmailCodePurpose.REGISTER, "a@b.co", "012345");

        assertThat(h).hasSize(64).doesNotContain("012345");
        assertThat(hasher.matches(EmailCodePurpose.REGISTER, "a@b.co", "012345", h)).isTrue();
        assertThat(hasher.matches(EmailCodePurpose.REGISTER, "a@b.co", "012346", h)).isFalse();
        assertThat(hasher.matches(EmailCodePurpose.PASSWORD_RESET, "a@b.co", "012345", h)).isFalse();
        assertThat(hasher.matches(EmailCodePurpose.REGISTER, "c@b.co", "012345", h)).isFalse();
        assertThat(hasher("secret-b").matches(EmailCodePurpose.REGISTER, "a@b.co", "012345", h)).isFalse();
    }
}
