package com.progress.lunchledger.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class LedgerDtos {

    private LedgerDtos() {
    }

    /**
     * @param totalOwed   sum of the colleague's lunch shares, i.e. what they ate (for "Me": my own spend)
     * @param takenOver   parts of other colleagues' tabs they took responsibility for
     * @param totalPaid   sum of payments received
     * @param handedOver  parts of their own tab other colleagues took over
     * @param balance     totalOwed + takenOver - totalPaid - handedOver; negative means the colleague has credit
     * @param unpaidCount lunches and taken-over parts still Pending or Partially paid
     */
    public record Totals(BigDecimal totalOwed, BigDecimal takenOver, BigDecimal totalPaid, BigDecimal handedOver,
                         BigDecimal balance, long unpaidCount, LocalDate lastLunchDate) {
    }

    public record LedgerItem(String name, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
    }

    public enum EntryType {
        LUNCH, PAYMENT,
        /** This colleague took on part of someone else's tab: a charge. */
        HANDOVER_IN,
        /** Part of this colleague's tab was taken over by others: works like a payment. */
        HANDOVER_OUT
    }

    /** One taker of a handover. {@code self} is the owner ("Me"). */
    public record HandoverParty(Long colleagueId, String name, boolean self, BigDecimal amount) {
    }

    /** A charge on the giver's tab that a handover paid off, and how much of it. */
    public record CoveredEntry(LocalDate date, String title, BigDecimal amount, List<LedgerItem> items) {
    }

    /**
     * @param fromSelf true when the giver is the owner ("Me"): only possible for a handover made on a lunch
     * @param lunchId  set when the handover was made on that lunch; it is then changed only by editing the lunch
     * @param covers   for {@code HANDOVER_IN}: the giver's lunches the handover settled, oldest first
     */
    public record HandoverInfo(Long handoverId, Long fromColleagueId, String fromName, boolean fromSelf, Long lunchId,
                               BigDecimal total, List<HandoverParty> parties, List<CoveredEntry> covers) {
    }

    /**
     * One row of a colleague's history. Lunch and {@code HANDOVER_IN} rows carry {@code charge}, {@code covered}
     * and {@code status}; payment and {@code HANDOVER_OUT} rows carry {@code payment} (the amount credited).
     * Handover rows also carry {@code handover}. {@code balanceAfter} is the running balance.
     */
    public record LedgerEntry(EntryType type, Long refId, LocalDate date, String title, String note,
                              List<LedgerItem> items, BigDecimal charge, BigDecimal covered, ShareStatus status,
                              BigDecimal payment, String method, BigDecimal balanceAfter, HandoverInfo handover) {
    }

    public record Ledger(Totals totals, List<LedgerEntry> entries) {
    }
}
