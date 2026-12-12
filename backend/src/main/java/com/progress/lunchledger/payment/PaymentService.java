package com.progress.lunchledger.payment;

import com.progress.lunchledger.activity.ActivityEvents.Change;
import com.progress.lunchledger.activity.ActivityEvents.PaymentChanged;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.lunch.LunchService;
import com.progress.lunchledger.payment.PaymentDtos.PaymentRequest;
import com.progress.lunchledger.payment.PaymentDtos.PaymentResponse;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository payments;
    private final ColleagueRepository colleagues;
    private final UserRepository users;
    private final LedgerService ledger;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    @Transactional(readOnly = true)
    public List<PaymentResponse> list(Long ownerId, LocalDate from, LocalDate to, Long colleagueId) {
        return payments.findInRange(ownerId, from == null ? LunchService.MIN_DATE : from, to == null ? LunchService.MAX_DATE : to)
                .stream()
                .filter(p -> colleagueId == null || p.getColleague().getId().equals(colleagueId))
                .map(PaymentResponse::of)
                .toList();
    }

    @Transactional
    public PaymentResponse create(Long ownerId, PaymentRequest req) {
        Payment p = new Payment();
        p.setOwner(users.getReferenceById(ownerId));
        apply(ownerId, p, req);
        payments.save(p);
        payments.flush();
        ledger.reallocate(Set.of(p.getColleague().getId()));
        events.publishEvent(new PaymentChanged(Change.CREATED, p.getColleague().getId(), p.getAmount(), null,
                p.getPaidOn(), p.getMethod()));
        return PaymentResponse.of(p);
    }

    /**
     * Records a payment read from a Gmail message. Joins the caller's transaction, so the payment and the
     * record that the message was processed commit or roll back together. The unique index on
     * (owner, gmail_message_id) refuses a second payment for the same message.
     */
    @Transactional
    public Payment recordFromGmail(Long ownerId, PaymentRequest req, String gmailMessageId) {
        Payment p = new Payment();
        p.setOwner(users.getReferenceById(ownerId));
        apply(ownerId, p, req);
        p.setSource(PaymentSource.GMAIL);
        p.setGmailMessageId(gmailMessageId);
        payments.save(p);
        payments.flush();
        ledger.reallocate(Set.of(p.getColleague().getId()));
        // Same email to the payer as a payment recorded by hand (sent only if this transaction commits).
        events.publishEvent(new PaymentChanged(Change.CREATED, p.getColleague().getId(), p.getAmount(), null,
                p.getPaidOn(), p.getMethod()));
        return p;
    }

    @Transactional
    public PaymentResponse update(Long ownerId, Long id, PaymentRequest req) {
        Payment p = owned(ownerId, id);
        Long beforeColleague = p.getColleague().getId();
        BigDecimal beforeAmount = p.getAmount();
        LocalDate beforeDate = p.getPaidOn();
        PaymentMethod beforeMethod = p.getMethod();
        Set<Long> affected = new HashSet<>(Set.of(beforeColleague));
        apply(ownerId, p, req);
        affected.add(p.getColleague().getId());
        payments.flush();
        ledger.reallocate(affected);
        if (!beforeColleague.equals(p.getColleague().getId())) {
            events.publishEvent(new PaymentChanged(Change.DELETED, beforeColleague, beforeAmount, null, beforeDate, beforeMethod));
            events.publishEvent(new PaymentChanged(Change.CREATED, p.getColleague().getId(), p.getAmount(), null,
                    p.getPaidOn(), p.getMethod()));
        } else if (beforeAmount.compareTo(p.getAmount()) != 0 || !beforeDate.equals(p.getPaidOn()) || beforeMethod != p.getMethod()) {
            // A note-only edit changes nothing the payer cares about.
            events.publishEvent(new PaymentChanged(Change.UPDATED, beforeColleague, p.getAmount(), beforeAmount,
                    p.getPaidOn(), p.getMethod()));
        }
        return PaymentResponse.of(p);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        Payment p = owned(ownerId, id);
        Long colleagueId = p.getColleague().getId();
        PaymentChanged event = new PaymentChanged(Change.DELETED, colleagueId, p.getAmount(), null, p.getPaidOn(), p.getMethod());
        payments.delete(p);
        payments.flush();
        ledger.reallocate(Set.of(colleagueId));
        events.publishEvent(event);
    }

    private void apply(Long ownerId, Payment p, PaymentRequest req) {
        Colleague c = colleagues.findOwned(req.colleagueId(), ownerId).orElseThrow(() -> ApiException.notFound("Colleague"));
        if (c.isSelf()) {
            throw ApiException.badRequest("You can't record a payment from yourself");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate paidOn = req.paidOn() == null ? today : req.paidOn();
        if (paidOn.isAfter(today)) {
            throw ApiException.badRequest("Payment date can't be in the future");
        }
        p.setColleague(c);
        p.setAmount(Money.of(req.amount()));
        p.setPaidOn(paidOn);
        p.setMethod(req.method() == null ? PaymentMethod.CASH : req.method());
        p.setNote(req.note() == null || req.note().isBlank() ? null : req.note().trim());
    }

    private Payment owned(Long ownerId, Long id) {
        return payments.findOwned(id, ownerId).orElseThrow(() -> ApiException.notFound("Payment"));
    }
}
