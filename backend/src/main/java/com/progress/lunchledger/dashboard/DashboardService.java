package com.progress.lunchledger.dashboard;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.handover.HandoverPartRepository;
import com.progress.lunchledger.handover.HandoverRepository;
import com.progress.lunchledger.dashboard.DashboardDtos.Bucket;
import com.progress.lunchledger.dashboard.DashboardDtos.ColleagueSpend;
import com.progress.lunchledger.dashboard.DashboardDtos.Dashboard;
import com.progress.lunchledger.dashboard.DashboardDtos.OutstandingColleague;
import com.progress.lunchledger.dashboard.DashboardDtos.Report;
import com.progress.lunchledger.dashboard.DashboardDtos.ReportTotals;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.lunch.LunchItemRepository;
import com.progress.lunchledger.lunch.LunchRepository;
import com.progress.lunchledger.lunch.LunchService;
import com.progress.lunchledger.lunch.LunchShareRepository;
import com.progress.lunchledger.payment.PaymentRepository;
import com.progress.lunchledger.user.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private static final int MAX_BUCKETS = 400;

    private final ColleagueRepository colleagues;
    private final LunchItemRepository lunchItems;
    private final LunchShareRepository lunchShares;
    private final LunchRepository lunches;
    private final PaymentRepository payments;
    private final HandoverRepository handovers;
    private final HandoverPartRepository handoverParts;
    private final LedgerService ledger;
    private final LunchService lunchService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Dashboard dashboard(Long ownerId) {
        LocalDate today = LocalDate.now(clock);
        LocalDate weekStart = Period.WEEKLY.startOf(today);
        LocalDate monthStart = Period.MONTHLY.startOf(today);

        List<Colleague> people = colleagues.findAllByOwner(ownerId).stream().filter(c -> !c.isSelf()).toList();
        Map<Long, Totals> totals = ledger.totalsFor(people);

        BigDecimal outstanding = Money.ZERO;
        BigDecimal credit = Money.ZERO;
        List<OutstandingColleague> owing = new ArrayList<>();
        for (Colleague c : people) {
            BigDecimal balance = totals.get(c.getId()).balance();
            if (balance.signum() > 0) {
                outstanding = outstanding.add(balance);
                Totals t = totals.get(c.getId());
                owing.add(new OutstandingColleague(c.getId(), c.getName(), UserSummary.of(c.getLinkedUser()), balance,
                        t.unpaidCount(), t.lastLunchDate()));
            } else if (balance.signum() < 0) {
                credit = credit.add(balance.negate());
            }
        }
        owing.sort(Comparator.comparing(OutstandingColleague::balance).reversed());

        return new Dashboard(today, weekStart, monthStart,
                Money.of(lunchItems.totalAllTime(ownerId)),
                Money.of(payments.totalAllTime(ownerId)),
                Money.of(outstanding), Money.of(credit),
                lunchShares.countUnpaid(ownerId) + handoverParts.countUnpaid(ownerId), owing.size(),
                Money.of(lunchItems.totalInRange(ownerId, today, today)),
                Money.of(lunchItems.totalInRange(ownerId, weekStart, today)),
                Money.of(lunchItems.totalInRange(ownerId, monthStart, today)),
                owing,
                lunchService.recent(ownerId, 5));
    }

    @Transactional(readOnly = true)
    public Report report(Long ownerId, Period period, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = period.startOf(from == null ? period.defaultFrom(today) : from);
        LocalDate endBucket = period.startOf(to == null ? today : to);
        if (endBucket.isBefore(start)) {
            throw ApiException.badRequest("'from' must be before 'to'");
        }
        LocalDate end = period.endOf(endBucket);

        Map<LocalDate, BigDecimal[]> spend = new HashMap<>();
        for (Object[] r : lunchItems.dailyTotals(ownerId, start, end)) {
            spend.put((LocalDate) r[0], new BigDecimal[]{(BigDecimal) r[1], (BigDecimal) r[2]});
        }
        for (Object[] r : handoverParts.selfTakenDaily(ownerId, start, end)) {
            // Parts of others' tabs I took on myself count as my own spending, on the handover date.
            BigDecimal[] s = spend.computeIfAbsent((LocalDate) r[0], d -> new BigDecimal[]{Money.ZERO, Money.ZERO});
            s[1] = s[1].add((BigDecimal) r[1]);
        }
        for (Object[] r : handoverParts.selfGivenDaily(ownerId, start, end)) {
            // Parts of my own food that others took over on a lunch stop being my own spending.
            BigDecimal[] s = spend.computeIfAbsent((LocalDate) r[0], d -> new BigDecimal[]{Money.ZERO, Money.ZERO});
            s[1] = s[1].subtract((BigDecimal) r[1]);
        }
        Map<LocalDate, Long> counts = new HashMap<>();
        for (Object[] r : lunches.countByDate(ownerId, start, end)) {
            counts.put((LocalDate) r[0], ((Number) r[1]).longValue());
        }
        Map<LocalDate, BigDecimal> collected = new HashMap<>();
        for (Object[] r : payments.dailyCollected(ownerId, start, end)) {
            collected.put((LocalDate) r[0], (BigDecimal) r[1]);
        }

        List<Bucket> buckets = new ArrayList<>();
        BigDecimal sumTotal = Money.ZERO, sumOwn = Money.ZERO, sumCollected = Money.ZERO;
        long sumCount = 0;
        for (LocalDate b = start; !b.isAfter(endBucket); b = period.next(b)) {
            if (buckets.size() >= MAX_BUCKETS) {
                throw ApiException.badRequest("That range is too long for a " + period.name().toLowerCase() + " report");
            }
            LocalDate bEnd = period.endOf(b);
            BigDecimal total = Money.ZERO, own = Money.ZERO, coll = Money.ZERO;
            long count = 0;
            for (LocalDate d = b; !d.isAfter(bEnd); d = d.plusDays(1)) {
                BigDecimal[] s = spend.get(d);
                if (s != null) {
                    total = total.add(s[0]);
                    own = own.add(s[1]);
                }
                coll = coll.add(Money.nz(collected.get(d)));
                count += counts.getOrDefault(d, 0L);
            }
            buckets.add(new Bucket(b, bEnd, period.label(b), Money.of(total), Money.of(own), count, Money.of(coll)));
            sumTotal = sumTotal.add(total);
            sumOwn = sumOwn.add(own);
            sumCollected = sumCollected.add(coll);
            sumCount += count;
        }

        List<ColleagueSpend> byColleague = byColleague(ownerId, start, end);

        return new Report(period, start, end, buckets,
                new ReportTotals(Money.of(sumTotal), Money.of(sumOwn), Money.of(sumCollected), sumCount), byColleague);
    }

    /** Per person: what they ate, adjusted by tab handovers dated in the range. Largest first. */
    private List<ColleagueSpend> byColleague(Long ownerId, LocalDate start, LocalDate end) {
        record Acc(BigDecimal[] v, long[] lunches) {
        }
        Map<Long, String> names = new HashMap<>();
        Map<Long, Boolean> self = new HashMap<>();
        Map<Long, Acc> acc = new LinkedHashMap<>();
        for (Object[] r : lunchItems.totalsByColleague(ownerId, start, end)) {
            Long id = (Long) r[0];
            names.put(id, (String) r[1]);
            self.put(id, (Boolean) r[2]);
            Acc a = acc.computeIfAbsent(id, k -> new Acc(new BigDecimal[]{Money.ZERO, Money.ZERO, Money.ZERO}, new long[1]));
            a.v()[0] = a.v()[0].add((BigDecimal) r[3]);
            a.lunches()[0] = ((Number) r[4]).longValue();
        }
        for (Object[] r : handoverParts.takenInRange(ownerId, start, end)) {
            Acc a = acc.computeIfAbsent((Long) r[0], k -> new Acc(new BigDecimal[]{Money.ZERO, Money.ZERO, Money.ZERO}, new long[1]));
            a.v()[1] = a.v()[1].add((BigDecimal) r[1]);
        }
        for (Object[] r : handovers.givenInRange(ownerId, start, end)) {
            Acc a = acc.computeIfAbsent((Long) r[0], k -> new Acc(new BigDecimal[]{Money.ZERO, Money.ZERO, Money.ZERO}, new long[1]));
            a.v()[2] = a.v()[2].add((BigDecimal) r[1]);
        }
        List<Long> unnamed = acc.keySet().stream().filter(id -> !names.containsKey(id)).toList();
        if (!unnamed.isEmpty()) {
            colleagues.findOwnedIn(ownerId, unnamed).forEach(c -> {
                names.put(c.getId(), c.getName());
                self.put(c.getId(), c.isSelf());
            });
        }
        List<ColleagueSpend> out = new ArrayList<>();
        acc.forEach((id, a) -> {
            BigDecimal eaten = Money.of(a.v()[0]), taken = Money.of(a.v()[1]), given = Money.of(a.v()[2]);
            out.add(new ColleagueSpend(id, names.get(id), Boolean.TRUE.equals(self.get(id)),
                    Money.of(eaten.add(taken).subtract(given)), eaten, taken, given, a.lunches()[0]));
        });
        out.sort(Comparator.comparing(ColleagueSpend::total).reversed());
        return out;
    }
}
