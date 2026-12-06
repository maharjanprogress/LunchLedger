package com.progress.lunchledger.activity;

import com.progress.lunchledger.activity.ActivityEvents.HandoverChanged;
import com.progress.lunchledger.activity.ActivityEvents.LunchSaved;
import com.progress.lunchledger.activity.ActivityEvents.PaymentChanged;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends activity emails once the change has committed, on a background thread: the user's save is never
 * slowed down by them, a rolled-back save sends nothing, and a failure here is only logged.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class ActivityEmailListener {

    private final ActivityEmails emails;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(LunchSaved e) {
        run("lunch " + e.lunchId(), () -> emails.lunchSaved(e));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(PaymentChanged e) {
        run("payment for colleague " + e.colleagueId(), () -> emails.paymentChanged(e));
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(HandoverChanged e) {
        run("handover from colleague " + e.giverId(), () -> emails.handoverChanged(e));
    }

    private static void run(String what, Runnable r) {
        try {
            r.run();
        } catch (RuntimeException ex) {
            log.warn("Could not prepare activity emails for {}: {}", what, ex.getMessage(), ex);
        }
    }
}
