package com.progress.lunchledger.activity;

import com.progress.lunchledger.payment.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

/**
 * Changes that the people involved are emailed about. Services publish these inside their transaction;
 * {@link ActivityEmailListener} picks them up on a background thread once that transaction has committed,
 * so saving never waits for, or fails because of, an email.
 */
public final class ActivityEvents {

    private ActivityEvents() {
    }

    public enum Change {CREATED, UPDATED, DELETED}

    /**
     * A lunch was recorded or edited.
     *
     * @param before per colleague, what the lunch added to their balance before the edit (see
     *               {@code LunchService.dues}); empty for a new lunch
     */
    public record LunchSaved(Long lunchId, boolean created, Map<Long, BigDecimal> before) {
        public LunchSaved {
            before = Map.copyOf(before);
        }
    }

    /**
     * A payment was recorded, changed or deleted. A payment moved to someone else is published as a
     * deletion for the old payer and a new payment for the new one.
     *
     * @param previousAmount for {@link Change#UPDATED}: the amount before the edit
     */
    public record PaymentChanged(Change change, Long colleagueId, BigDecimal amount, BigDecimal previousAmount,
                                 LocalDate paidOn, PaymentMethod method) {
    }

    /**
     * A handover made from a colleague's tab was made, changed or deleted. (Handovers made on a lunch are
     * part of {@link LunchSaved}.)
     *
     * @param before taker → amount before the change; empty when created
     * @param after  taker → amount after the change; empty when deleted
     */
    public record HandoverChanged(Change change, Long giverId, LocalDate handedOn,
                                  Map<Long, BigDecimal> before, Map<Long, BigDecimal> after) {
        public HandoverChanged {
            before = Map.copyOf(before);
            after = Map.copyOf(after);
        }
    }
}
