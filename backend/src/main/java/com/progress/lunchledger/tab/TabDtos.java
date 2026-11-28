package com.progress.lunchledger.tab;

import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.user.UserSummary;

import java.math.BigDecimal;
import java.util.List;

public final class TabDtos {

    private TabDtos() {
    }

    /** What I owe one friend who tagged me in their colleague list. */
    public record TabSummary(Long tabId, UserSummary owner, String listedAs, Totals totals) {
    }

    public record TabsResponse(BigDecimal totalOwed, List<TabSummary> tabs) {
    }

    public record TabDetail(TabSummary tab, Ledger ledger) {
    }
}
