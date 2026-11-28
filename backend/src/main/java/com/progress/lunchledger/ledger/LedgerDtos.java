package com.progress.lunchledger.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class LedgerDtos {

    private LedgerDtos() {
    }

    /**
     * @param totalOwed   sum of the colleague's lunch shares (for "Me": my own spend)
     * @param totalPaid   sum of payments received
     * @param balance     totalOwed - totalPaid; negative means the colleague has credit
     * @param unpaidCount shares still Pending or Partially paid
     */
    public record Totals(BigDecimal totalOwed, BigDecimal totalPaid, BigDecimal balance, long unpaidCount,
                         LocalDate lastLunchDate) {
    }

    public record LedgerItem(String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public enum EntryType {LUNCH, PAYMENT}

    /**
     * One row of a colleague's history. Lunch rows carry {@code charge}, {@code covered} and {@code status};
     * payment rows carry {@code payment} and {@code method}. {@code balanceAfter} is the running balance.
     */
    public record LedgerEntry(EntryType type, Long refId, LocalDate date, String title, String note,
                              List<LedgerItem> items, BigDecimal charge, BigDecimal covered, ShareStatus status,
                              BigDecimal payment, String method, BigDecimal balanceAfter) {
    }

    public record Ledger(Totals totals, List<LedgerEntry> entries) {
    }
}
