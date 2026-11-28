package com.progress.lunchledger.ledger;

import com.progress.lunchledger.ledger.FifoAllocator.Allocation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FifoAllocatorTest {

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    @Test
    void noPaymentsLeavesEverythingPending() {
        List<Allocation> out = FifoAllocator.allocate(List.of(rs("250"), rs("300")), BigDecimal.ZERO);
        assertThat(out).extracting(Allocation::status).containsExactly(ShareStatus.PENDING, ShareStatus.PENDING);
        assertThat(out).extracting(Allocation::paid).containsExactly(rs("0.00"), rs("0.00"));
    }

    @Test
    void paymentSettlesOldestFirstThenPartiallyCoversNext() {
        List<Allocation> out = FifoAllocator.allocate(List.of(rs("250"), rs("300"), rs("180")), rs("400"));
        assertThat(out).extracting(Allocation::status)
                .containsExactly(ShareStatus.PAID, ShareStatus.PARTIAL, ShareStatus.PENDING);
        assertThat(out).extracting(Allocation::paid).containsExactly(rs("250.00"), rs("150.00"), rs("0.00"));
    }

    @Test
    void exactPaymentSettlesAll() {
        List<Allocation> out = FifoAllocator.allocate(List.of(rs("120.50"), rs("79.50")), rs("200"));
        assertThat(out).extracting(Allocation::status).containsOnly(ShareStatus.PAID);
    }

    @Test
    void overpaymentPaysAllAndExcessIsCredit() {
        List<Allocation> out = FifoAllocator.allocate(List.of(rs("100"), rs("100")), rs("500"));
        assertThat(out).extracting(Allocation::status).containsOnly(ShareStatus.PAID);
        assertThat(out).extracting(Allocation::paid).containsExactly(rs("100.00"), rs("100.00"));
    }

    @Test
    void zeroAmountShareCountsAsPaid() {
        List<Allocation> out = FifoAllocator.allocate(List.of(rs("0"), rs("50")), BigDecimal.ZERO);
        assertThat(out).extracting(Allocation::status).containsExactly(ShareStatus.PAID, ShareStatus.PENDING);
    }

    @Test
    void creditCarriesForwardToNewLunches() {
        // Paid 500 up front; lunches added later still consume it in order.
        List<Allocation> out = FifoAllocator.allocate(List.of(rs("200"), rs("200"), rs("200")), rs("500"));
        assertThat(out).extracting(Allocation::status)
                .containsExactly(ShareStatus.PAID, ShareStatus.PAID, ShareStatus.PARTIAL);
        assertThat(out.get(2).paid()).isEqualByComparingTo("100");
    }
}
