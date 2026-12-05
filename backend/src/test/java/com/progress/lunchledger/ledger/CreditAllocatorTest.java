package com.progress.lunchledger.ledger;

import com.progress.lunchledger.ledger.CreditAllocator.Slice;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CreditAllocatorTest {

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    @Test
    void eachCreditCoversTheOldestChargesStillOpen() {
        // Lunches 60, 30, 50. A 40 payment, then a 90 handover.
        List<List<Slice>> out = CreditAllocator.allocate(List.of(rs("60"), rs("30"), rs("50")), List.of(rs("40"), rs("90")));
        assertThat(out.get(0)).containsExactly(new Slice(0, rs("40.00")));
        assertThat(out.get(1)).containsExactly(new Slice(0, rs("20.00")), new Slice(1, rs("30.00")), new Slice(2, rs("40.00")));
    }

    @Test
    void creditBeyondAllChargesCoversNothingMore() {
        List<List<Slice>> out = CreditAllocator.allocate(List.of(rs("50")), List.of(rs("80"), rs("10")));
        assertThat(out.get(0)).containsExactly(new Slice(0, rs("50.00")));
        assertThat(out.get(1)).isEmpty();
    }

    @Test
    void zeroChargesAreSkipped() {
        List<List<Slice>> out = CreditAllocator.allocate(List.of(rs("0"), rs("25")), List.of(rs("25")));
        assertThat(out.get(0)).containsExactly(new Slice(1, rs("25.00")));
    }

    @Test
    void perChargeTotalsMatchFifoOnTheSum() {
        List<BigDecimal> charges = List.of(rs("120.50"), rs("79.50"), rs("300"), rs("45"));
        List<BigDecimal> credits = List.of(rs("100"), rs("150.25"), rs("60"));
        List<List<Slice>> out = CreditAllocator.allocate(charges, credits);

        BigDecimal[] covered = {rs("0"), rs("0"), rs("0"), rs("0")};
        out.forEach(list -> list.forEach(s -> covered[s.charge()] = covered[s.charge()].add(s.amount())));
        List<FifoAllocator.Allocation> fifo = FifoAllocator.allocate(charges, rs("310.25"));
        for (int i = 0; i < charges.size(); i++) {
            assertThat(covered[i]).isEqualByComparingTo(fifo.get(i).paid());
        }
    }
}
