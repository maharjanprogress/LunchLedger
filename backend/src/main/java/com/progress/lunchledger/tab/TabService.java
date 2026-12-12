package com.progress.lunchledger.tab;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.common.Money;
import com.progress.lunchledger.gmail.GmailConnection;
import com.progress.lunchledger.gmail.GmailConnectionRepository;
import com.progress.lunchledger.gmail.GmailDtos.PayerCheckOutcome;
import com.progress.lunchledger.gmail.GmailDtos.PayerCheckResponse;
import com.progress.lunchledger.gmail.GmailSender;
import com.progress.lunchledger.gmail.GmailSyncService;
import com.progress.lunchledger.gmail.GmailSyncService.Credit;
import com.progress.lunchledger.gmail.GmailSyncService.RunResult;
import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.paymentqr.PaymentQrService;
import com.progress.lunchledger.tab.TabDtos.PayTo;
import com.progress.lunchledger.tab.TabDtos.TabDetail;
import com.progress.lunchledger.tab.TabDtos.TabSummary;
import com.progress.lunchledger.tab.TabDtos.TabsResponse;
import com.progress.lunchledger.user.UserRepository;
import com.progress.lunchledger.user.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Read-only view for a user of the colleague entries other users have linked to them. */
@Service
@RequiredArgsConstructor
public class TabService {

    private final ColleagueRepository colleagues;
    private final LedgerService ledger;
    private final PaymentQrService qrCodes;
    private final GmailConnectionRepository gmailConnections;
    private final GmailSyncService gmailSync;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public TabsResponse list(Long me) {
        List<Colleague> linked = colleagues.findLinkedTo(me);
        Map<Long, Totals> totals = ledger.totalsFor(linked);
        List<TabSummary> tabs = linked.stream()
                .map(c -> new TabSummary(c.getId(), UserSummary.of(c.getOwner()), c.getName(), totals.get(c.getId())))
                .toList();
        BigDecimal owed = tabs.stream().map(t -> t.totals().balance().max(BigDecimal.ZERO))
                .reduce(Money.ZERO, BigDecimal::add);
        return new TabsResponse(owed, tabs);
    }

    @Transactional(readOnly = true)
    public TabDetail get(Long me, Long tabId) {
        Colleague c = linked(me, tabId);
        Ledger l = ledger.ledger(c);
        return new TabDetail(new TabSummary(c.getId(), UserSummary.of(c.getOwner()), c.getName(), l.totals()), l, payTo(me, c));
    }

    /**
     * "I've just paid, check now": runs the owner's Gmail check right away. Same lease and cooldown as the
     * owner's own "Check now", and the answer only covers this payer's entry.
     */
    public PayerCheckResponse checkPayment(Long me, Long tabId) {
        Long connectionId = monitoredConnectionId(me, tabId);
        RunResult r = gmailSync.runManual(connectionId);
        Optional<BigDecimal> recorded = r.credits().stream().filter(cr -> cr.colleagueId().equals(tabId))
                .map(Credit::amount).reduce(BigDecimal::add);
        PayerCheckOutcome outcome = recorded.isPresent() ? PayerCheckOutcome.RECORDED
                : r.reviewColleagueIds().contains(tabId) ? PayerCheckOutcome.PENDING_REVIEW
                : PayerCheckOutcome.NOT_FOUND;
        return new PayerCheckResponse(outcome, recorded.orElse(null), Instant.now().plus(GmailSyncService.MANUAL_COOLDOWN));
    }

    /** Everything read here is fetched eagerly, so no transaction is needed. */
    Long monitoredConnectionId(Long me, Long tabId) {
        Colleague c = linked(me, tabId);
        return gmailConnections.findByUserId(c.getOwner().getId()).filter(GmailConnection::isMonitoring)
                .map(GmailConnection::getId)
                .orElseThrow(() -> ApiException.badRequest(c.getOwner().getFullName() + " hasn't turned on automatic payment checks"));
    }

    private PayTo payTo(Long me, Colleague c) {
        Long ownerId = c.getOwner().getId();
        Optional<GmailConnection> gmail = gmailConnections.findByUserId(ownerId).filter(GmailConnection::isMonitoring);
        String hint = gmail.filter(g -> g.getSenders().stream().anyMatch(GmailSender::isIncludesRemarks))
                .flatMap(g -> g.getKeywords().stream().findFirst())
                .flatMap(k -> users.findById(me).map(u -> k + " " + u.getUsername()))
                .orElse(null);
        Instant checkAt = gmail.map(GmailConnection::getLastManualSyncAt)
                .map(t -> t.plus(GmailSyncService.MANUAL_COOLDOWN))
                .filter(t -> t.isAfter(Instant.now()))
                .orElse(null);
        return new PayTo(qrCodes.visibleTo(me, ownerId), hint, gmail.isPresent(), checkAt);
    }

    private Colleague linked(Long me, Long tabId) {
        return colleagues.findLinkedToById(tabId, me).filter(c -> !c.isSelf()).orElseThrow(() -> ApiException.notFound("Tab"));
    }
}
