package com.progress.lunchledger.lunch;

import com.progress.lunchledger.ledger.ShareStatus;
import com.progress.lunchledger.lunch.LunchDtos.LunchStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LunchStatusTest {

    private static LunchShare share(ShareStatus s) {
        LunchShare share = new LunchShare();
        share.setStatus(s);
        return share;
    }

    @Test
    void onlyMyOwnFoodIsSettled() {
        assertThat(LunchService.statusOf(List.of(share(ShareStatus.SELF)))).isEqualTo(LunchStatus.SETTLED);
        assertThat(LunchService.summaryStatus(0, 0, 0)).isEqualTo(LunchStatus.SETTLED);
    }

    @Test
    void mixedSharesArePartial() {
        assertThat(LunchService.statusOf(List.of(share(ShareStatus.SELF), share(ShareStatus.PAID), share(ShareStatus.PENDING))))
                .isEqualTo(LunchStatus.PARTIAL);
        assertThat(LunchService.summaryStatus(1, 1, 2)).isEqualTo(LunchStatus.PARTIAL);
    }

    @Test
    void nothingPaidIsPending() {
        assertThat(LunchService.statusOf(List.of(share(ShareStatus.SELF), share(ShareStatus.PENDING), share(ShareStatus.PENDING))))
                .isEqualTo(LunchStatus.PENDING);
        assertThat(LunchService.summaryStatus(2, 2, 2)).isEqualTo(LunchStatus.PENDING);
    }

    @Test
    void allPaidIsSettled() {
        assertThat(LunchService.statusOf(List.of(share(ShareStatus.PAID), share(ShareStatus.PAID)))).isEqualTo(LunchStatus.SETTLED);
        assertThat(LunchService.summaryStatus(0, 0, 2)).isEqualTo(LunchStatus.SETTLED);
    }
}
