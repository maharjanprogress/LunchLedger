package com.progress.lunchledger.lunch;

import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.lunch.LunchDtos.LunchStatus;
import com.progress.lunchledger.lunch.LunchService.Owed;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LunchStatusTest {

    private static BigDecimal rs(String v) {
        return new BigDecimal(v);
    }

    /** A share with nothing handed over on the lunch. */
    private static List<Owed> shares(ShareStatus... statuses) {
        List<Owed> out = new ArrayList<>();
        for (ShareStatus s : statuses) {
            BigDecimal paid = switch (s) {
                case PAID, SELF -> rs("100");
                case PARTIAL -> rs("40");
                case PENDING -> rs("0");
            };
            Owed.ofShare(rs("100"), paid, s, rs("0")).ifPresent(out::add);
        }
        return out;
    }

    @Test
    void onlyMyOwnFoodIsSettled() {
        assertThat(LunchService.statusOf(shares(ShareStatus.SELF))).isEqualTo(LunchStatus.SETTLED);
        assertThat(LunchService.outstanding(shares(ShareStatus.SELF))).isEqualByComparingTo("0");
    }

    @Test
    void mixedSharesArePartial() {
        assertThat(LunchService.statusOf(shares(ShareStatus.SELF, ShareStatus.PAID, ShareStatus.PENDING)))
                .isEqualTo(LunchStatus.PARTIAL);
    }

    @Test
    void nothingPaidIsPending() {
        assertThat(LunchService.statusOf(shares(ShareStatus.SELF, ShareStatus.PENDING, ShareStatus.PENDING)))
                .isEqualTo(LunchStatus.PENDING);
        assertThat(LunchService.outstanding(shares(ShareStatus.PENDING, ShareStatus.PARTIAL))).isEqualByComparingTo("160");
    }

    @Test
    void allPaidIsSettled() {
        assertThat(LunchService.statusOf(shares(ShareStatus.PAID, ShareStatus.PAID))).isEqualTo(LunchStatus.SETTLED);
    }

    /** Kapil's 200 with 90 handed to Babita on the lunch: nobody has paid anything, so it's still Pending. */
    @Test
    void aHandoverOnTheLunchIsNotAPayment() {
        List<Owed> owed = new ArrayList<>();
        Owed.ofShare(rs("200"), rs("90"), ShareStatus.PARTIAL, rs("90")).ifPresent(owed::add);
        Owed.ofPart(rs("90"), rs("0"), ShareStatus.PENDING).ifPresent(owed::add);

        assertThat(owed).extracting(Owed::amount).usingElementComparator(BigDecimal::compareTo)
                .containsExactly(rs("110"), rs("90"));
        assertThat(LunchService.statusOf(owed)).isEqualTo(LunchStatus.PENDING);
        assertThat(LunchService.outstanding(owed)).isEqualByComparingTo("200");
    }

    @Test
    void aFullyHandedOverShareOwesNothing() {
        assertThat(Owed.ofShare(rs("200"), rs("200"), ShareStatus.PAID, rs("200"))).isEmpty();
    }

    /** My own 200, Kapil takes 90 of it: only Kapil's part is to be collected. */
    @Test
    void myShareHandedToAColleagueIsCollectedFromThem() {
        List<Owed> owed = new ArrayList<>();
        Owed.ofShare(rs("200"), rs("200"), ShareStatus.SELF, rs("90")).ifPresent(owed::add);
        Owed.ofPart(rs("90"), rs("50"), ShareStatus.PARTIAL).ifPresent(owed::add);
        Owed.ofPart(rs("30"), rs("30"), ShareStatus.SELF).ifPresent(owed::add);

        assertThat(LunchService.outstanding(owed)).isEqualByComparingTo("40");
        assertThat(LunchService.statusOf(owed)).isEqualTo(LunchStatus.PARTIAL);
    }
}
