package com.progress.lunchledger.gmail.parse;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SenderAddressTest {

    @Test
    void parsesNamedAndBareAddresses() {
        assertThat(SenderAddress.parse("Example Bank - Alert System <DoNot_Reply@Bank.com.np>")).contains("donot_reply@bank.com.np");
        assertThat(SenderAddress.parse("txn@bank.com.np")).contains("txn@bank.com.np");
        assertThat(SenderAddress.parse("\"Bank, Alerts\" <txn@bank.com.np>")).contains("txn@bank.com.np");
    }

    @Test
    void refusesUnclearSenders() {
        assertThat(SenderAddress.parse("a@x.com <b@y.com>, <c@z.com>")).isEmpty();
        assertThat(SenderAddress.parse("Bank Alerts")).isEmpty();
        assertThat(SenderAddress.parse(null)).isEmpty();
    }

    @Test
    void domainIsLowerCased() {
        assertThat(SenderAddress.domain("txn@Bank.COM.np")).isEqualTo("bank.com.np");
    }
}
