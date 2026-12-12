package com.progress.lunchledger.tab;

import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrCodeResponse;
import com.progress.lunchledger.user.UserSummary;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class TabDtos {

    private TabDtos() {
    }

    /** What I owe one friend who tagged me in their colleague list. */
    public record TabSummary(Long tabId, UserSummary owner, String listedAs, Totals totals) {
    }

    public record TabsResponse(BigDecimal totalOwed, List<TabSummary> tabs) {
    }

    /**
     * How to pay the owner.
     *
     * @param qrCodes          the owner's payment QR codes (images at /api/payment-qr/{id}/image)
     * @param remarkHint       what to write in the payment remarks so the owner's Gmail check can match it,
     *                         e.g. "lunchledger ram"; null if the owner doesn't have automatic checks on
     * @param canCheck         the owner's Gmail is being checked, so "I've paid, check now" works
     * @param checkAvailableAt when a check can next be asked for (null: now)
     */
    public record PayTo(List<QrCodeResponse> qrCodes, String remarkHint, boolean canCheck, Instant checkAvailableAt) {
    }

    public record TabDetail(TabSummary tab, Ledger ledger, PayTo payTo) {
    }
}
