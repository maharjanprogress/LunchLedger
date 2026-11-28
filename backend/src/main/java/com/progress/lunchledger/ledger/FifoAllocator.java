package com.progress.lunchledger.ledger;

import com.progress.lunchledger.common.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Spreads a colleague's total payments across their lunch shares, oldest first.
 * Pure function so the money rules are easy to test.
 */
public final class FifoAllocator {

    private FifoAllocator() {
    }

    public record Allocation(BigDecimal paid, ShareStatus status) {
    }

    /**
     * @param shareAmounts share amounts ordered oldest → newest
     * @param totalPaid    sum of all payments received from the colleague
     * @return one allocation per share, in the same order. Any excess payment is left as credit.
     */
    public static List<Allocation> allocate(List<BigDecimal> shareAmounts, BigDecimal totalPaid) {
        BigDecimal remaining = Money.nz(totalPaid).max(BigDecimal.ZERO);
        List<Allocation> out = new ArrayList<>(shareAmounts.size());
        for (BigDecimal raw : shareAmounts) {
            BigDecimal amount = Money.of(raw);
            BigDecimal paid = Money.of(remaining.min(amount).max(BigDecimal.ZERO));
            remaining = remaining.subtract(paid);
            ShareStatus status;
            if (paid.compareTo(amount) >= 0) {
                status = ShareStatus.PAID;
            } else if (paid.signum() > 0) {
                status = ShareStatus.PARTIAL;
            } else {
                status = ShareStatus.PENDING;
            }
            out.add(new Allocation(paid, status));
        }
        return out;
    }
}
