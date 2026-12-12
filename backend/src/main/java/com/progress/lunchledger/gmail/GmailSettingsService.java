package com.progress.lunchledger.gmail;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.gmail.GmailDtos.Activity;
import com.progress.lunchledger.gmail.GmailDtos.MessageView;
import com.progress.lunchledger.gmail.GmailDtos.SenderDto;
import com.progress.lunchledger.gmail.GmailDtos.SettingsRequest;
import com.progress.lunchledger.gmail.GmailDtos.SettingsResponse;
import com.progress.lunchledger.payment.Payment;
import com.progress.lunchledger.payment.PaymentDtos.PaymentRequest;
import com.progress.lunchledger.payment.PaymentDtos.PaymentResponse;
import com.progress.lunchledger.payment.PaymentService;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Gmail tracking settings, status and the review list, as the owner sees them. */
@Service
@RequiredArgsConstructor
public class GmailSettingsService {

    private static final int REVIEW_LIMIT = 50;
    private static final int RECENT_LIMIT = 15;

    private final GmailConnectionRepository connections;
    private final GmailMessageRepository messages;
    private final ColleagueRepository colleagues;
    private final UserRepository users;
    private final PaymentService paymentService;
    private final GmailLeases leases;
    private final GmailFeature feature;

    @Transactional(readOnly = true)
    public SettingsResponse get(Long userId) {
        return connections.findByUserId(userId).map(c -> toResponse(c, userId)).orElseGet(() -> new SettingsResponse(
                feature.available(), GmailStatus.DISCONNECTED, false, null, null, null, null, null, null, null, null, null,
                List.of(GmailDtos.DEFAULT_KEYWORD), List.of(), GmailConnection.DEFAULT_INTERVAL_MINUTES,
                GmailDtos.INTERVALS, feature.maxAutoAmount(), null, messages.countReview(userId)));
    }

    /**
     * Saves keywords, senders and interval. If Gmail is already connected and this is the first complete
     * setup, monitoring starts now: that moment is the setup time, and older email is never read.
     */
    @Transactional
    public SettingsResponse update(Long userId, SettingsRequest req) {
        if (!GmailDtos.INTERVALS.contains(req.intervalMinutes())) {
            throw ApiException.badRequest("Pick one of the offered intervals (at least 15 minutes)");
        }
        GmailConnection c = connections.findByUserId(userId).orElseGet(() -> {
            GmailConnection n = new GmailConnection();
            n.setUser(users.getReferenceById(userId));
            return n;
        });

        Set<String> keywords = req.keywords().stream().map(k -> k.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        c.getKeywords().retainAll(keywords);
        c.getKeywords().addAll(keywords);

        // Update in place by address: replacing rows would insert before deleting and hit the unique key.
        Map<String, SenderDto> wanted = new LinkedHashMap<>();
        for (SenderDto s : req.senders()) {
            wanted.putIfAbsent(s.address().trim().toLowerCase(Locale.ROOT), s);
        }
        c.getSenders().removeIf(s -> !wanted.containsKey(s.getAddress()));
        for (Map.Entry<String, SenderDto> e : wanted.entrySet()) {
            GmailSender existing = c.getSenders().stream().filter(s -> s.getAddress().equals(e.getKey())).findFirst().orElse(null);
            if (existing != null) {
                existing.setMethod(e.getValue().method());
                existing.setIncludesRemarks(e.getValue().includesRemarks());
            } else {
                c.getSenders().add(new GmailSender(c, e.getKey(), e.getValue().method(), e.getValue().includesRemarks()));
            }
        }

        Instant now = Instant.now();
        boolean intervalChanged = c.getIntervalMinutes() != req.intervalMinutes();
        c.setIntervalMinutes(req.intervalMinutes());
        if (c.getStatus() == GmailStatus.ACTIVE && c.getMonitoringSince() == null) {
            c.setMonitoringSince(now);
            c.setSyncCursor(now);
            c.setNextSyncAt(now);
        } else if (intervalChanged && c.getStatus() == GmailStatus.ACTIVE && c.getMonitoringSince() != null) {
            Instant next = c.getLastSyncAt() == null ? now : c.getLastSyncAt().plusSeconds(60L * req.intervalMinutes());
            c.setNextSyncAt(next.isBefore(now) ? now : next);
        }
        connections.save(c);
        return toResponse(c, userId);
    }

    @Transactional(readOnly = true)
    public Activity activity(Long userId) {
        List<GmailMessage> review = messages.findByOutcome(userId, List.of(MessageOutcome.REVIEW), PageRequest.of(0, REVIEW_LIMIT));
        List<GmailMessage> recent = messages.findByOutcome(userId, List.of(MessageOutcome.CREDITED, MessageOutcome.RECORDED),
                PageRequest.of(0, RECENT_LIMIT));
        Set<Long> ids = new LinkedHashSet<>();
        review.forEach(m -> ids.add(m.getColleagueId()));
        recent.forEach(m -> ids.add(m.getColleagueId()));
        ids.remove(null);
        Map<Long, String> names = ids.isEmpty() ? Map.of() : colleagues.findOwnedIn(userId, ids).stream()
                .collect(Collectors.toMap(Colleague::getId, Colleague::getName));
        String gmail = connections.findByUserId(userId).map(GmailConnection::getGmailAddress).orElse(null);
        Function<GmailMessage, MessageView> view = m -> toView(m, names, gmail);
        return new Activity(review.stream().map(view).toList(), recent.stream().map(view).toList());
    }

    @Transactional(readOnly = true)
    public long reviewCount(Long userId) {
        return messages.countReview(userId);
    }

    /** Records a payment from a review item. The row lock and the unique index make a second click a no-op. */
    @Transactional
    public PaymentResponse recordFromReview(Long userId, Long messageId, PaymentRequest req) {
        GmailMessage m = messages.lockOwned(messageId, userId).orElseThrow(() -> ApiException.notFound("Email"));
        if (m.getOutcome() != MessageOutcome.REVIEW) {
            throw ApiException.conflict("This email was already handled");
        }
        Payment p = paymentService.recordFromGmail(userId, req, m.getGmailMessageId());
        m.setOutcome(MessageOutcome.RECORDED);
        m.setPaymentId(p.getId());
        m.setColleagueId(p.getColleague().getId());
        m.setAmount(p.getAmount());
        m.setMethod(p.getMethod());
        m.setResolvedAt(Instant.now());
        return PaymentResponse.of(p);
    }

    @Transactional
    public void dismiss(Long userId, Long messageId) {
        GmailMessage m = messages.lockOwned(messageId, userId).orElseThrow(() -> ApiException.notFound("Email"));
        if (m.getOutcome() != MessageOutcome.REVIEW) {
            throw ApiException.conflict("This email was already handled");
        }
        m.setOutcome(MessageOutcome.DISMISSED);
        m.setResolvedAt(Instant.now());
    }

    /** The connection to check for a manual "Check now", or 400 if there is none to check. */
    @Transactional(readOnly = true)
    public long monitoredConnectionId(Long userId) {
        return connections.findByUserId(userId).filter(GmailConnection::isMonitoring).map(GmailConnection::getId)
                .orElseThrow(() -> ApiException.badRequest("Connect Gmail and add a sender first"));
    }

    SettingsResponse toResponse(GmailConnection c, Long userId) {
        List<SenderDto> senders = c.getSenders().stream()
                .map(s -> new SenderDto(s.getAddress(), s.getMethod(), s.isIncludesRemarks())).toList();
        List<String> keywords = c.getKeywords().isEmpty() ? List.of(GmailDtos.DEFAULT_KEYWORD) : new ArrayList<>(c.getKeywords());
        return new SettingsResponse(feature.available(), c.getStatus(), c.isMonitoring(), c.getGmailAddress(),
                c.getConnectedAt(), c.getMonitoringSince(), c.getLastSyncAt(), c.getLastSuccessAt(),
                c.isMonitoring() ? c.getNextSyncAt() : null, c.getLastError(), c.getLastRunCredited(), c.getLastRunReview(),
                keywords, senders, c.getIntervalMinutes(), GmailDtos.INTERVALS, feature.maxAutoAmount(),
                leases.manualAvailableAt(c.getLastManualSyncAt(), GmailSyncService.MANUAL_COOLDOWN),
                messages.countReview(userId));
    }

    private static MessageView toView(GmailMessage m, Map<Long, String> names, String gmailAddress) {
        String url = gmailAddress == null ? null
                : "https://mail.google.com/mail/?authuser=" + URLEncoder.encode(gmailAddress, StandardCharsets.UTF_8)
                + "#all/" + m.getGmailMessageId();
        return new MessageView(m.getId(), m.getReceivedAt(), m.getSender(), m.getSubject(), m.getOutcome(), m.getReason(),
                m.getDetail(), m.getAmount(), m.getUsername(), m.getColleagueId(),
                m.getColleagueId() == null ? null : names.get(m.getColleagueId()), m.getPaymentId(), m.getMethod(), url);
    }
}
