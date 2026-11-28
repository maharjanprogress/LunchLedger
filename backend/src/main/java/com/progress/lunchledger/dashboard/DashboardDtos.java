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

    /** {@code ownShare} is what the user spent on their own food; {@code collected} is payments received. */
    public record Bucket(LocalDate start, LocalDate end, String label, BigDecimal total, BigDecimal ownShare,
                         long lunchCount, BigDecimal collected) {
    }

    public record ColleagueSpend(Long colleagueId, String name, boolean self, BigDecimal total, long lunchCount) {
    }

    public record ReportTotals(BigDecimal total, BigDecimal ownShare, BigDecimal collected, long lunchCount) {
    }

    public record Report(Period period, LocalDate from, LocalDate to, List<Bucket> buckets, ReportTotals totals,
                         List<ColleagueSpend> byColleague) {
    }
}
