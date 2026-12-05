package com.progress.lunchledger.dashboard;

import com.progress.lunchledger.lunch.LunchDtos.LunchSummary;
import com.progress.lunchledger.user.UserSummary;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class DashboardDtos {

    private DashboardDtos() {
    }

    public record OutstandingColleague(Long colleagueId, String name, UserSummary linkedUser, BigDecimal balance,
                                       long unpaidCount, LocalDate lastLunchDate) {
    }

    public record Dashboard(LocalDate today, LocalDate weekStart, LocalDate monthStart,
                            BigDecimal totalExpenses, BigDecimal totalCollected, BigDecimal totalOutstanding,
                            BigDecimal totalCredit, long pendingPayments, long colleaguesOwing,
                            BigDecimal todayTotal, BigDecimal weekTotal, BigDecimal monthTotal,
                            List<OutstandingColleague> outstanding, List<LunchSummary> recentLunches) {
    }

    /**
     * {@code ownShare} is what the user spent on their own food plus parts of others' tabs they took on
     * themself; {@code collected} is payments received.
     */
    public record Bucket(LocalDate start, LocalDate end, String label, BigDecimal total, BigDecimal ownShare,
                         long lunchCount, BigDecimal collected) {
    }

    /**
     * What one person accounts for in a range: {@code eaten} on lunches, plus parts of other tabs they
     * {@code takenOver}, minus parts of their own tab others took over ({@code handedOver}), by handover date.
     * {@code total} is that net amount.
     */
    public record ColleagueSpend(Long colleagueId, String name, boolean self, BigDecimal total, BigDecimal eaten,
                                 BigDecimal takenOver, BigDecimal handedOver, long lunchCount) {
    }

    public record ReportTotals(BigDecimal total, BigDecimal ownShare, BigDecimal collected, long lunchCount) {
    }

    public record Report(Period period, LocalDate from, LocalDate to, List<Bucket> buckets, ReportTotals totals,
                         List<ColleagueSpend> byColleague) {
    }
}
