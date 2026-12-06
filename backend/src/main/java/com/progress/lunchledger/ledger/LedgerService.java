package com.progress.lunchledger.ledger;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverPart;
import com.progress.lunchledger.handover.HandoverPartRepository;
import com.progress.lunchledger.handover.HandoverRepository;
import com.progress.lunchledger.ledger.LedgerDtos.CoveredEntry;
import com.progress.lunchledger.ledger.LedgerDtos.EntryType;
import com.progress.lunchledger.ledger.LedgerDtos.HandoverInfo;
import com.progress.lunchledger.ledger.LedgerDtos.HandoverParty;
import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.LedgerEntry;
import com.progress.lunchledger.ledger.LedgerDtos.LedgerItem;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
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
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LedgerService {

    private final LunchShareRepository shares;
    private final LunchItemRepository items;
    private final PaymentRepository payments;
    private final ColleagueRepository colleagues;
    private final HandoverRepository handovers;
    private final HandoverPartRepository handoverParts;

    /**
     * Something a colleague owes: a lunch share, or a part of another tab they took over. Exactly one of
     * {@code share} and {@code part} is set. {@link #CHARGE_ORDER} is the order credits settle them in.
     */
    private record Charge(LocalDate date, int kind, long id, BigDecimal amount, LunchShare share, HandoverPart part) {
        static Charge of(LunchShare s) {
            return new Charge(s.getLunch().getLunchDate(), 0, s.getLunch().getId(), s.getAmount(), s, null);
        }

        static Charge of(HandoverPart p) {
            return new Charge(p.getHandover().getHandedOn(), 1, p.getHandover().getId(), p.getAmount(), null, p);
        }

        void settle(BigDecimal paid, ShareStatus status) {
            if (share != null) {
                share.setPaidAmount(paid);
                share.setStatus(status);
            } else {
                part.setPaidAmount(paid);
                part.setStatus(status);
            }
        }
    }

    private static final Comparator<Charge> CHARGE_ORDER = Comparator.comparing(Charge::date)
            .thenComparingInt(Charge::kind).thenComparingLong(Charge::id);

    /** Oldest first: lunches before taken-over parts on the same day. */
    private List<Charge> chargesOf(Long colleagueId) {
        List<Charge> list = new ArrayList<>();
        shares.findByColleagueOldestFirst(colleagueId).forEach(s -> list.add(Charge.of(s)));
        handoverParts.findTakenBy(colleagueId).forEach(p -> list.add(Charge.of(p)));
        list.sort(CHARGE_ORDER);
        return list;
    }

    /**
     * Re-applies every payment and handed-over amount of each colleague to what they owe, and updates each
     * lunch share's and taken-over part's paid amount and status. A part of a lunch share handed over on
     * that lunch pays off that share; all other credit settles what is left, oldest first. Called after any
     * lunch, payment or handover change.
     */
    @Transactional
    public void reallocate(Collection<Long> colleagueIds) {
        for (Colleague c : colleagues.findAllById(colleagueIds)) {
            List<Charge> list = chargesOf(c.getId());
            if (c.isSelf()) {
                list.forEach(ch -> ch.settle(ch.amount(), ShareStatus.SELF));
                continue;
            }
            List<Handover> given = handovers.findGivenBy(c.getId());
            Map<Long, BigDecimal> aimed = lunchCredits(given);
            BigDecimal credit = Money.nz(payments.sumByColleague(c.getId()));
            for (Handover h : given) {
                if (h.getLunch() == null) {
                    credit = credit.add(h.total());
                }
            }
            List<BigDecimal> preCovered = list.stream()
                    .map(ch -> ch.share() == null ? BigDecimal.ZERO : aimed.getOrDefault(ch.share().getLunch().getId(), BigDecimal.ZERO))
                    .toList();
            List<FifoAllocator.Allocation> alloc = FifoAllocator.allocate(list.stream().map(Charge::amount).toList(), preCovered, credit);
            for (int i = 0; i < list.size(); i++) {
                list.get(i).settle(alloc.get(i).paid(), alloc.get(i).status());
            }
        }
    }

    /** Per lunch id: how much of the giver's share on that lunch was handed over on the lunch itself. */
    private static Map<Long, BigDecimal> lunchCredits(List<Handover> given) {
        Map<Long, BigDecimal> out = new HashMap<>();
        for (Handover h : given) {
            if (h.getLunch() != null) {
                out.merge(h.getLunch().getId(), h.total(), BigDecimal::add);
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Map<Long, Totals> totalsFor(Collection<Colleague> list) {
        Map<Long, Totals> out = new HashMap<>();
        if (list.isEmpty()) {
            return out;
        }
        List<Long> ids = list.stream().map(Colleague::getId).toList();
        Map<Long, Object[]> shareAgg = byFirstColumn(shares.aggregatesByColleague(ids));
        Map<Long, Object[]> takenAgg = byFirstColumn(handoverParts.aggregatesByColleague(ids));
        Map<Long, BigDecimal> paid = sums(payments.sumsByColleague(ids));
        Map<Long, BigDecimal> given = sums(handovers.sumsGivenBy(ids));

        for (Colleague c : list) {
            Object[] agg = shareAgg.get(c.getId());
            Object[] taken = takenAgg.get(c.getId());
            BigDecimal owed = agg == null ? Money.ZERO : Money.of((BigDecimal) agg[1]);
            BigDecimal takenOver = taken == null ? Money.ZERO : Money.of((BigDecimal) taken[1]);
            long unpaid = (agg == null ? 0 : ((Number) agg[3]).longValue()) + (taken == null ? 0 : ((Number) taken[2]).longValue());
            LocalDate last = agg == null ? null : (LocalDate) agg[4];
            BigDecimal totalPaid = Money.of(paid.get(c.getId()));
            BigDecimal handedOver = Money.of(given.get(c.getId()));
            BigDecimal balance = c.isSelf() ? Money.ZERO
                    : Money.of(owed.add(takenOver).subtract(totalPaid).subtract(handedOver));
            out.put(c.getId(), new Totals(owed, takenOver, totalPaid, handedOver, balance, c.isSelf() ? 0 : unpaid, last));
        }
        return out;
    }

    public Totals totalsFor(Colleague c) {
        return totalsFor(List.of(c)).get(c.getId());
    }

    /** Full chronological history for one colleague with a running balance. */
    @Transactional(readOnly = true)
    public Ledger ledger(Colleague c) {
        Map<Long, List<LedgerItem>> itemsByLunch = itemsByLunch(c.getId());

        record Row(LocalDate date, int order, Long id, LedgerEntry partial) {
        }
        List<Row> rows = new ArrayList<>();
        for (LunchShare s : shares.findByColleagueOldestFirst(c.getId())) {
            rows.add(new Row(s.getLunch().getLunchDate(), 0, s.getLunch().getId(), new LedgerEntry(
                    EntryType.LUNCH, s.getLunch().getId(), s.getLunch().getLunchDate(),
                    s.getLunch().getRestaurant().getName(), s.getLunch().getNote(),
                    itemsByLunch.getOrDefault(s.getLunch().getId(), List.of()),
                    s.getAmount(), s.getPaidAmount(), s.getStatus(), null, null, null, null)));
        }

        List<HandoverPart> taken = handoverParts.findTakenBy(c.getId());
        if (!taken.isEmpty()) {
            Map<Long, Handover> full = handovers.findWithParts(taken.stream().map(p -> p.getHandover().getId()).toList())
                    .stream().collect(Collectors.toMap(Handover::getId, Function.identity()));
            Map<Long, Map<Long, List<CoveredEntry>>> coverByGiver = new HashMap<>();
            for (HandoverPart p : taken) {
                Handover h = full.get(p.getHandover().getId());
                Map<Long, List<CoveredEntry>> cover = coverByGiver.computeIfAbsent(h.getFromColleague().getId(), this::coverage);
                rows.add(new Row(h.getHandedOn(), 1, h.getId(), new LedgerEntry(
                        EntryType.HANDOVER_IN, h.getId(), h.getHandedOn(), takenTitle(h), h.getNote(), List.of(),
                        p.getAmount(), p.getPaidAmount(), p.getStatus(), null, null, null,
                        info(h, cover.getOrDefault(h.getId(), List.of())))));
            }
        }

        for (Payment p : payments.findByColleague(c.getId())) {
            rows.add(new Row(p.getPaidOn(), 2, p.getId(), new LedgerEntry(
                    EntryType.PAYMENT, p.getId(), p.getPaidOn(), "Payment received", p.getNote(), List.of(),
                    null, null, null, p.getAmount(), p.getMethod().name(), null, null)));
        }
        for (Handover h : handovers.findGivenBy(c.getId())) {
            rows.add(new Row(h.getHandedOn(), 3, h.getId(), new LedgerEntry(
                    EntryType.HANDOVER_OUT, h.getId(), h.getHandedOn(),
                    h.getLunch() == null ? "Tab handed over" : "Part of lunch handed over", h.getNote(), List.of(),
                    null, null, null, Money.of(h.total()), null, null, info(h, List.of()))));
        }
        rows.sort(Comparator.comparing(Row::date).thenComparingInt(Row::order).thenComparing(Row::id));

        BigDecimal running = Money.ZERO;
        List<LedgerEntry> entries = new ArrayList<>(rows.size());
        for (Row r : rows) {
            LedgerEntry e = r.partial();
            if (!c.isSelf()) {
                running = e.charge() != null ? running.add(e.charge()) : running.subtract(e.payment());
            }
            entries.add(new LedgerEntry(e.type(), e.refId(), e.date(), e.title(), e.note(), e.items(), e.charge(),
                    e.covered(), e.status(), e.payment(), e.method(), Money.of(running), e.handover()));
        }
        return new Ledger(totalsFor(c), entries);
    }

    /**
     * Which of the giver's charges each of their handovers paid off. Credits (payments and handovers) are
     * applied in date order to the oldest charges still open, so a handover covers what was outstanding
     * when it was made.
     */
    private Map<Long, List<CoveredEntry>> coverage(Long giverId) {
        List<Charge> charges = chargesOf(giverId);
        Map<Long, List<LedgerItem>> itemsByLunch = itemsByLunch(giverId);

        record Credit(LocalDate date, int kind, long id, BigDecimal amount) {
        }
        Map<Long, List<CoveredEntry>> out = new HashMap<>();
        // Handovers made on a lunch pay off the giver's share of that lunch, before anything else.
        BigDecimal[] left = charges.stream().map(Charge::amount).map(Money::of).toArray(BigDecimal[]::new);
        List<Credit> credits = new ArrayList<>();
        payments.findByColleague(giverId).forEach(p -> credits.add(new Credit(p.getPaidOn(), 0, p.getId(), p.getAmount())));
        for (Handover h : handovers.findGivenBy(giverId)) {
            if (h.getLunch() == null) {
                credits.add(new Credit(h.getHandedOn(), 1, h.getId(), h.total()));
                continue;
            }
            BigDecimal rest = Money.of(h.total());
            List<CoveredEntry> covers = new ArrayList<>();
            for (int i = 0; i < charges.size() && rest.signum() > 0; i++) {
                Charge ch = charges.get(i);
                if (ch.share() != null && ch.share().getLunch().getId().equals(h.getLunch().getId())) {
                    BigDecimal take = rest.min(left[i]);
                    if (take.signum() > 0) {
                        covers.add(covered(ch, Money.of(take), itemsByLunch));
                        left[i] = left[i].subtract(take);
                        rest = rest.subtract(take);
                    }
                }
            }
            out.put(h.getId(), covers);
        }
        credits.sort(Comparator.comparing(Credit::date).thenComparingInt(Credit::kind).thenComparingLong(Credit::id));

        List<List<CreditAllocator.Slice>> slices = CreditAllocator.allocate(List.of(left), credits.stream().map(Credit::amount).toList());

        for (int i = 0; i < credits.size(); i++) {
            Credit cr = credits.get(i);
            if (cr.kind() != 1) {
                continue;
            }
            out.put(cr.id(), slices.get(i).stream().map(sl -> covered(charges.get(sl.charge()), sl.amount(), itemsByLunch)).toList());
        }
        return out;
    }

    private static CoveredEntry covered(Charge ch, BigDecimal amount, Map<Long, List<LedgerItem>> itemsByLunch) {
        if (ch.share() != null) {
            return new CoveredEntry(ch.date(), ch.share().getLunch().getRestaurant().getName(), amount,
                    itemsByLunch.getOrDefault(ch.share().getLunch().getId(), List.of()));
        }
        return new CoveredEntry(ch.date(), takenTitle(ch.part().getHandover()), amount, List.of());
    }

    /** How a taker's ledger names a part they took over. */
    private static String takenTitle(Handover h) {
        String giver = h.getFromColleague().isSelf() ? h.getOwner().getFullName() : h.getFromColleague().getName();
        return h.getLunch() == null ? "Took over " + giver + "'s tab" : "Took over part of " + giver + "'s lunch";
    }

    private static HandoverInfo info(Handover h, List<CoveredEntry> covers) {
        List<HandoverParty> parties = h.getParts().stream()
                .map(p -> new HandoverParty(p.getColleague().getId(), p.getColleague().getName(), p.getColleague().isSelf(),
                        p.getAmount()))
                .toList();
        return new HandoverInfo(h.getId(), h.getFromColleague().getId(), h.getFromColleague().getName(),
                h.getFromColleague().isSelf(), h.getLunch() == null ? null : h.getLunch().getId(),
                Money.of(h.total()), parties, covers);
    }

    private Map<Long, List<LedgerItem>> itemsByLunch(Long colleagueId) {
        return items.findByColleague(colleagueId).stream().collect(Collectors.groupingBy(li -> li.getLunch().getId(),
                Collectors.mapping(i -> new LedgerItem(i.getItemName(), i.getQuantity(), i.getUnitPrice(), i.getLineTotal()),
                        Collectors.toList())));
    }

    private static Map<Long, Object[]> byFirstColumn(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> r));
    }

    private static Map<Long, BigDecimal> sums(List<Object[]> rows) {
        return rows.stream().collect(Collectors.toMap(r -> (Long) r[0], r -> (BigDecimal) r[1]));
    }
}
