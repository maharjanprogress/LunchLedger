package com.progress.lunchledger.activity;

import com.progress.lunchledger.activity.ActivityEvents.Change;
import com.progress.lunchledger.activity.ActivityEvents.HandoverChanged;
import com.progress.lunchledger.activity.ActivityEvents.LunchSaved;
import com.progress.lunchledger.activity.ActivityEvents.PaymentChanged;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.handover.Handover;
import com.progress.lunchledger.handover.HandoverPart;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.lunch.Lunch;
import com.progress.lunchledger.lunch.LunchRepository;
import com.progress.lunchledger.lunch.LunchService;
import com.progress.lunchledger.lunch.LunchShare;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailPublisher;
import com.progress.lunchledger.payment.PaymentMethod;
import com.progress.lunchledger.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The emails a linked colleague gets when the friend who keeps their tab records something for them. This
 * picks who hears about a change and the values each email needs; the mail service owns the wording.
 * <p>
 * Only colleagues linked to a LunchLedger account (and who haven't turned these emails off) are emailed;
 * "Me" never is. Each method reads the committed state in its own transaction, so it runs after the
 * change it reports on (see {@link ActivityEmailListener}).
 */
@Component
@RequiredArgsConstructor
public class ActivityEmails {

    static final String LUNCH = "lunch-activity";
    static final String PAYMENT = "payment-activity";
    static final String HANDOVER = "handover-activity";

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH);

    private final LunchRepository lunches;
    private final ColleagueRepository colleagues;
    private final LedgerService ledger;
    private final EmailPublisher publisher;
    private final AppProperties props;

    /**
     * A new lunch: everyone on it or taking part of it. An edited lunch: only people whose part of it
     * changed, including people added to it or taken off it.
     */
    @Transactional(readOnly = true)
    public void lunchSaved(LunchSaved e) {
        Lunch lunch = lunches.findById(e.lunchId()).orElse(null);
        if (lunch == null) {
            return; // deleted again before we got to it
        }
        Map<Long, BigDecimal> before = e.before();
        Map<Long, BigDecimal> after = LunchService.dues(lunch);
        Set<Long> changed = new LinkedHashSet<>();
        for (Long id : union(before.keySet(), after.keySet())) {
            BigDecimal b = before.get(id), a = after.get(id);
            if (e.created() || b == null || a == null || b.compareTo(a) != 0) {
                changed.add(id);
            }
        }
        List<Colleague> to = recipients(changed);
        if (to.isEmpty()) {
            return;
        }
        Map<Long, Totals> totals = ledger.totalsFor(to);
        Map<Long, BigDecimal> food = lunch.getShares().stream()
                .collect(Collectors.toMap(s -> s.getColleague().getId(), LunchShare::getAmount));
        User owner = lunch.getOwner();

        for (Colleague c : to) {
            Long id = c.getId();
            String change = e.created() ? "recorded" : !before.containsKey(id) ? "added" : !after.containsKey(id) ? "removed" : "updated";
            Map<String, String> data = base(c, owner, totals.get(id));
            data.put("change", change);
            data.put("restaurant", lunch.getRestaurant().getName());
            data.put("lunchDate", DAY.format(lunch.getLunchDate()));
            data.put("amount", Money.text(after.getOrDefault(id, BigDecimal.ZERO)));
            if (before.containsKey(id)) {
                data.put("previousAmount", Money.text(before.get(id)));
            }
            if (after.containsKey(id)) {
                List<String> coveredBy = new ArrayList<>();
                List<String> tookOver = new ArrayList<>();
                BigDecimal covered = BigDecimal.ZERO, took = BigDecimal.ZERO;
                for (Handover h : lunch.getHandovers()) {
                    for (HandoverPart p : h.getParts()) {
                        if (h.getFromColleague().getId().equals(id)) {
                            coveredBy.add(nameOf(p.getColleague(), owner) + " " + Money.text(p.getAmount()));
                            covered = covered.add(p.getAmount());
                        } else if (p.getColleague().getId().equals(id)) {
                            tookOver.add(nameOf(h.getFromColleague(), owner) + " " + Money.text(p.getAmount()));
                            took = took.add(p.getAmount());
                        }
                    }
                }
                if (food.containsKey(id) && (!coveredBy.isEmpty() || !tookOver.isEmpty())) {
                    data.put("foodAmount", Money.text(food.get(id)));
                }
                if (!coveredBy.isEmpty()) {
                    data.put("coveredBy", String.join(", ", coveredBy));
                    data.put("coveredAmount", Money.text(covered));
                }
                if (!tookOver.isEmpty()) {
                    data.put("tookOverFrom", String.join(", ", tookOver));
                    data.put("tookOverAmount", Money.text(took));
                }
            }
            send(LUNCH, c, data);
        }
    }

    @Transactional(readOnly = true)
    public void paymentChanged(PaymentChanged e) {
        List<Colleague> to = recipients(List.of(e.colleagueId()));
        if (to.isEmpty()) {
            return;
        }
        Colleague c = to.getFirst();
        Map<String, String> data = base(c, c.getOwner(), ledger.totalsFor(c));
        data.put("change", switch (e.change()) {
            case CREATED -> "recorded";
            case UPDATED -> "updated";
            case DELETED -> "deleted";
        });
        data.put("amount", Money.text(e.amount()));
        if (e.previousAmount() != null) {
            data.put("previousAmount", Money.text(e.previousAmount()));
        }
        data.put("paidOn", DAY.format(e.paidOn()));
        data.put("method", methodLabel(e.method()));
        send(PAYMENT, c, data);
    }

    /**
     * The giver hears about any change to the handover; a taker only when their own part changed.
     */
    @Transactional(readOnly = true)
    public void handoverChanged(HandoverChanged e) {
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(e.giverId());
        ids.addAll(e.before().keySet());
        ids.addAll(e.after().keySet());
        Map<Long, Colleague> people = colleagues.findAllById(ids).stream()
                .collect(Collectors.toMap(Colleague::getId, Function.identity()));
        Colleague giver = people.get(e.giverId());
        if (giver == null) {
            return;
        }
        User owner = giver.getOwner();

        Set<Long> changed = new LinkedHashSet<>();
        for (Long id : union(e.before().keySet(), e.after().keySet())) {
            BigDecimal b = e.before().get(id), a = e.after().get(id);
            if (b == null || a == null || b.compareTo(a) != 0) {
                changed.add(id);
            }
        }
        if (changed.isEmpty()) {
            return; // only the note or date changed
        }
        Set<Long> notify = new LinkedHashSet<>(changed);
        notify.add(e.giverId());
        List<Colleague> to = recipients(notify);
        if (to.isEmpty()) {
            return;
        }
        Map<Long, Totals> totals = ledger.totalsFor(to);
        String handedOn = DAY.format(e.handedOn());

        for (Colleague c : to) {
            Long id = c.getId();
            Map<String, String> data = base(c, owner, totals.get(id));
            data.put("handedOn", handedOn);
            if (id.equals(e.giverId())) {
                data.put("role", "giver");
                data.put("change", e.change().name().toLowerCase(Locale.ROOT));
                Map<Long, BigDecimal> parts = e.change() == Change.DELETED ? e.before() : e.after();
                data.put("amount", Money.text(sum(parts)));
                if (e.change() == Change.UPDATED) {
                    data.put("previousAmount", Money.text(sum(e.before())));
                }
                data.put("takers", parts.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(p -> nameOf(people.get(p.getKey()), owner) + " " + Money.text(p.getValue()))
                        .collect(Collectors.joining(", ")));
            } else {
                BigDecimal b = e.before().get(id), a = e.after().get(id);
                data.put("role", "taker");
                data.put("giverName", nameOf(giver, owner));
                data.put("change", switch (e.change()) {
                    case CREATED -> "created";
                    case DELETED -> "deleted";
                    case UPDATED -> b == null ? "added" : a == null ? "removed" : "updated";
                });
                data.put("amount", Money.text(a != null ? a : b));
                if (b != null && a != null) {
                    data.put("previousAmount", Money.text(b));
                }
            }
            send(HANDOVER, c, data);
        }
    }

    /** Of these colleagues, the ones linked to an account that wants these emails; never "Me". */
    private List<Colleague> recipients(Iterable<Long> ids) {
        List<Colleague> out = new ArrayList<>();
        for (Colleague c : colleagues.findAllById(ids)) {
            User u = c.getLinkedUser();
            if (!c.isSelf() && u != null && u.isActivityEmails() && u.getEmail() != null && !u.getEmail().isBlank()) {
                out.add(c);
            }
        }
        out.sort((a, b) -> a.getId().compareTo(b.getId()));
        return out;
    }

    /** The values every activity email has: who it's to, who did it, their balance now and where to look. */
    private Map<String, String> base(Colleague c, User owner, Totals totals) {
        String app = props.frontendUrl().replaceAll("/+$", "");
        BigDecimal balance = totals == null ? BigDecimal.ZERO : totals.balance();
        Map<String, String> data = new HashMap<>();
        data.put("recipientName", c.getLinkedUser().getFullName());
        data.put("actorId", String.valueOf(owner.getId()));
        data.put("actorName", owner.getFullName());
        data.put("balance", Money.text(balance.abs()));
        data.put("balanceKind", balance.signum() > 0 ? "owe" : balance.signum() < 0 ? "credit" : "settled");
        data.put("actionUrl", app + "/tabs/" + c.getId());
        data.put("settingsUrl", app + "/profile");
        data.put("appUrl", app);
        return data;
    }

    private void send(String template, Colleague c, Map<String, String> data) {
        publisher.publish(EmailMessage.create(template, c.getLinkedUser().getEmail(), data));
    }

    /** How the linked person knows someone on the owner's list: "Me" is the owner, by their name. */
    private static String nameOf(Colleague c, User owner) {
        return c.isSelf() ? owner.getFullName() : c.getName();
    }

    static String methodLabel(PaymentMethod m) {
        return switch (m == null ? PaymentMethod.OTHER : m) {
            case CASH -> "cash";
            case WALLET -> "wallet";
            case BANK_TRANSFER -> "bank transfer";
            case OTHER -> "other";
        };
    }

    private static BigDecimal sum(Map<Long, BigDecimal> m) {
        return m.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static <T> Set<T> union(Set<T> a, Set<T> b) {
        Set<T> out = new LinkedHashSet<>(a);
        out.addAll(b);
        return out;
    }
}
