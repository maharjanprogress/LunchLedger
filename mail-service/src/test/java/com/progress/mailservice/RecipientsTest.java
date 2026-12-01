package com.progress.mailservice;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RecipientsTest {

    @Test
    void validatesAddresses() {
        assertThat(Recipients.isValid("ram.thapa@gmail.com")).isTrue();
        assertThat(Recipients.isValid("someone@mail.progress.com.np")).isTrue();
        assertThat(Recipients.isValid(null)).isFalse();
        assertThat(Recipients.isValid("no-at-sign")).isFalse();
        assertThat(Recipients.isValid("two@@gmail.com")).isFalse();
        assertThat(Recipients.isValid("space in@gmail.com")).isFalse();
        assertThat(Recipients.isValid("nodot@localhost")).isFalse();
    }

    @Test
    void reservedDomainsAreUndeliverable() {
        assertThat(Recipients.isUndeliverable("progress@lunchledger.local")).isTrue();
        assertThat(Recipients.isUndeliverable("a@box.TEST")).isTrue();
        assertThat(Recipients.isUndeliverable("a@example.com")).isTrue();
        assertThat(Recipients.isUndeliverable("a@mail.example.org")).isTrue();
        assertThat(Recipients.isUndeliverable("a@corp.internal")).isTrue();
        assertThat(Recipients.isUndeliverable("ram@gmail.com")).isFalse();
        assertThat(Recipients.isUndeliverable("ram@notexample.com")).isFalse();
    }

    @Test
    void masksForLogs() {
        assertThat(Recipients.mask("ram.thapa@Gmail.com")).isEqualTo("r***@gmail.com");
        assertThat(Recipients.mask("@x.com")).isEqualTo("***");
        assertThat(Recipients.mask(null)).isEqualTo("***");
    }
}
