package com.progress.lunchledger.ledger;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.ledger.LedgerDtos.EntryType;
import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.LedgerEntry;
import com.progress.lunchledger.ledger.LedgerDtos.LedgerItem;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.lunch.LunchItem;
import com.progress.lunchledger.lunch.LunchItemRepository;
import com.progress.lunchledger.lunch.LunchShare;
import com.progress.lunchledger.lunch.LunchShareRepository;
import com.progress.lunchledger.payment.Payment;
import com.progress.lunchledger.payment.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LedgerService {

    private final LunchShareRepository shares;
    private final LunchItemRepository items;
    private final PaymentRepository payments;
    private final ColleagueRepository colleagues;

    /**
     * Re-applies every payment of each colleague to their shares, oldest lunch first, and updates
     * each share's paid amount and status. Called after any lunch or payment change.
     */
    @Transactional
    public void reallocate(Collection<Long> colleagueIds) {
        for (Colleague c : colleagues.findAllById(colleagueIds)) {
            List<LunchShare> list = shares.findByColleagueOldestFirst(c.getId());
            if (c.isSelf()) {
                list.forEach(s -> {
                    s.setPaidAmount(s.getAmount());
                    s.setStatus(ShareStatus.SELF);
                });
                continue;
            }
            List<FifoAllocator.Allocation> alloc = FifoAllocator.allocate(
                    list.stream().map(LunchShare::getAmount).toList(), payments.sumByColleague(c.getId()));
            for (int i = 0; i < list.size(); i++) {
                list.get(i).setPaidAmount(alloc.get(i).paid());
                list.get(i).setStatus(alloc.get(i).status());
            }
        }
    }

    @Transactional(readOnly = true)
    public Map<Long, Totals> totalsFor(Collection<Colleague> list) {
        Map<Long, Totals> out = new HashMap<>();
        if (list.isEmpty()) {
            return out;
        }
        List<Long> ids = list.stream().map(Colleague::getId).toList();
        Map<Long, Object[]> shareAgg = shares.aggregatesByColleague(ids).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> r));
        Map<Long, BigDecimal> paid = payments.sumsByColleague(ids).stream()
                .collect(Collectors.toMap(r -> (Long) r[0], r -> (BigDecimal) r[1]));

        for (Colleague c : list) {
            Object[] agg = shareAgg.get(c.getId());
            BigDecimal owed = agg == null ? Money.ZERO : Money.of((BigDecimal) agg[1]);
            long unpaid = agg == null ? 0 : ((Number) agg[3]).longValue();
            LocalDate last = agg == null ? null : (LocalDate) agg[4];
            BigDecimal totalPaid = Money.of(paid.get(c.getId()));
            BigDecimal balance = c.isSelf() ? Money.ZERO : Money.of(owed.subtract(totalPaid));
            out.put(c.getId(), new Totals(owed, totalPaid, balance, c.isSelf() ? 0 : unpaid, last));
        }
        return out;
    }

    public Totals totalsFor(Colleague c) {
        return totalsFor(List.of(c)).get(c.getId());
    }

    /** Full chronological history for one colleague with a running balance. */
    @Transactional(readOnly = true)
    public Ledger ledger(Colleague c) {
        Map<Long, List<LunchItem>> itemsByLunch = items.findByColleague(c.getId()).stream()
                .collect(Collectors.groupingBy(li -> li.getLunch().getId()));

        record Row(LocalDate date, int order, Long id, LedgerEntry partial) {
        }
        List<Row> rows = new ArrayList<>();
        for (LunchShare s : shares.findByColleagueOldestFirst(c.getId())) {
            List<LedgerItem> li = itemsByLunch.getOrDefault(s.getLunch().getId(), List.of()).stream()
                    .map(i -> new LedgerItem(i.getItemName(), i.getQuantity(), i.getUnitPrice(), i.getLineTotal()))
                    .toList();
            rows.add(new Row(s.getLunch().getLunchDate(), 0, s.getLunch().getId(), new LedgerEntry(
                    EntryType.LUNCH, s.getLunch().getId(), s.getLunch().getLunchDate(),
                    s.getLunch().getRestaurant().getName(), s.getLunch().getNote(), li,
                    s.getAmount(), s.getPaidAmount(), s.getStatus(), null, null, null)));
        }
        for (Payment p : payments.findByColleague(c.getId())) {
            rows.add(new Row(p.getPaidOn(), 1, p.getId(), new LedgerEntry(
                    EntryType.PAYMENT, p.getId(), p.getPaidOn(), "Payment received", p.getNote(), List.of(),
                    null, null, null, p.getAmount(), p.getMethod().name(), null)));
        }
        rows.sort(Comparator.comparing(Row::date).thenComparingInt(Row::order).thenComparing(Row::id));

        BigDecimal running = Money.ZERO;
        List<LedgerEntry> entries = new ArrayList<>(rows.size());
        for (Row r : rows) {
            LedgerEntry e = r.partial();
            if (!c.isSelf()) {
                running = e.type() == EntryType.LUNCH ? running.add(e.charge()) : running.subtract(e.payment());
            }
            entries.add(new LedgerEntry(e.type(), e.refId(), e.date(), e.title(), e.note(), e.items(), e.charge(),
                    e.covered(), e.status(), e.payment(), e.method(), Money.of(running)));
        }
        return new Ledger(totalsFor(c), entries);
    }
}
