package com.progress.lunchledger.gmail;

import com.progress.lunchledger.payment.PaymentMethod;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** A snapshot of one connection's settings, taken when a sync starts. */
record SyncContext(Long connectionId, Long userId, Instant monitoringSince, Map<String, SenderRule> senders,
                   List<String> keywords, BigDecimal maxAutoAmount) {

    record SenderRule(String address, PaymentMethod method, boolean includesRemarks) {
    }
}
