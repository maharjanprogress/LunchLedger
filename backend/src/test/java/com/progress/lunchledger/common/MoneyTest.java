package com.progress.lunchledger.common;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @Test
    void textUsesSouthAsianGrouping() {
        assertThat(Money.text(new BigDecimal("0"))).isEqualTo("Rs. 0.00");
        assertThat(Money.text(new BigDecimal("90"))).isEqualTo("Rs. 90.00");
        assertThat(Money.text(new BigDecimal("1200.5"))).isEqualTo("Rs. 1,200.50");
        assertThat(Money.text(new BigDecimal("100000"))).isEqualTo("Rs. 1,00,000.00");
        assertThat(Money.text(new BigDecimal("12345678.9"))).isEqualTo("Rs. 1,23,45,678.90");
        assertThat(Money.text(new BigDecimal("-450"))).isEqualTo("-Rs. 450.00");
    }
}
