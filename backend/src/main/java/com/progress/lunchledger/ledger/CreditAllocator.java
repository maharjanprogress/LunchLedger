package com.progress.lunchledger.ledger;

import com.progress.lunchledger.common.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Applies credits (payments, handed-over amounts) one at a time to the oldest charges they haven't covered
 * yet, and records which charges each credit landed on. The per-charge totals match {@link FifoAllocator}
 * given the sum of the same credits; this only adds the "which credit paid for what" breakdown.
 */
public final class CreditAllocator {

    private CreditAllocator() {
    }

    /** {@code amount} of the charge at index {@code charge} was covered by this credit. */
    public record Slice(int charge, BigDecimal amount) {
    }

    /**
     * @param charges amounts ordered oldest → newest
     * @param credits amounts in the order they are applied
     * @return per credit, the slices it covered, oldest charge first. Credit beyond all charges covers nothing.
     */
    public static List<List<Slice>> allocate(List<BigDecimal> charges, List<BigDecimal> credits) {
        BigDecimal[] left = charges.stream().map(Money::of).toArray(BigDecimal[]::new);
        int next = 0;
        List<List<Slice>> out = new ArrayList<>(credits.size());
        for (BigDecimal raw : credits) {
            BigDecimal remaining = Money.nz(raw).max(BigDecimal.ZERO);
            List<Slice> slices = new ArrayList<>();
            while (remaining.signum() > 0 && next < left.length) {
                BigDecimal take = remaining.min(left[next]);
                if (take.signum() > 0) {
                    slices.add(new Slice(next, Money.of(take)));
                    left[next] = left[next].subtract(take);
                    remaining = remaining.subtract(take);
                }
                if (left[next].signum() <= 0) {
                    next++;
                }
            }
            out.add(slices);
        }
        return out;
    }
}
