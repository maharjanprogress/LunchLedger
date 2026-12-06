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
        return allocate(shareAmounts, null, totalPaid);
    }

    /**
     * Like {@link #allocate(List, BigDecimal)}, but some charges already have credit aimed at them (a part of
     * a lunch share handed over on that lunch). That credit settles its own charge first; whatever it can't
     * use (more than the charge) joins {@code credit}, which then settles what is left oldest first.
     *
     * @param amounts    charge amounts ordered oldest → newest
     * @param preCovered credit aimed at each charge, same order; null or a shorter list means none
     * @param credit     credit for no charge in particular (payments, handovers of the whole tab)
     */
    public static List<Allocation> allocate(List<BigDecimal> amounts, List<BigDecimal> preCovered, BigDecimal credit) {
        int n = amounts.size();
        BigDecimal[] own = new BigDecimal[n];
        BigDecimal remaining = Money.nz(credit).max(BigDecimal.ZERO);
        for (int i = 0; i < n; i++) {
            BigDecimal amount = Money.of(amounts.get(i));
            BigDecimal aimed = preCovered == null || i >= preCovered.size()
                    ? BigDecimal.ZERO : Money.nz(preCovered.get(i)).max(BigDecimal.ZERO);
            own[i] = Money.of(aimed.min(amount.max(BigDecimal.ZERO)));
            remaining = remaining.add(aimed.subtract(own[i]));
        }
        List<Allocation> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            BigDecimal amount = Money.of(amounts.get(i));
            BigDecimal open = amount.subtract(own[i]);
            BigDecimal fifo = Money.of(remaining.min(open).max(BigDecimal.ZERO));
            remaining = remaining.subtract(fifo);
            BigDecimal paid = Money.of(own[i].add(fifo));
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
