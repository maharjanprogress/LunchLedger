package com.progress.lunchledger.gmail;

import com.progress.lunchledger.payment.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class GmailDtos {

    private GmailDtos() {
    }

    /** Polling intervals offered, in minutes. 15 is the minimum. */
    public static final List<Integer> INTERVALS = List.of(15, 30, 60, 120, 360, 720, 1440);
    public static final int MAX_SENDERS = 10;
    public static final int MAX_KEYWORDS = 5;
    public static final String DEFAULT_KEYWORD = "lunchledger";

    public record SenderDto(
            @NotBlank(message = "Enter the sender's email address")
            @Email(message = "Enter a valid sender email address") @Size(max = 255) String address,
            @NotNull(message = "Pick a payment method for this sender") PaymentMethod method,
            boolean includesRemarks) {
    }

    public record SettingsRequest(
            @NotEmpty(message = "Add at least one keyword")
            @Size(max = MAX_KEYWORDS, message = "Use at most 5 keywords")
            List<@NotBlank @Pattern(regexp = "^[A-Za-z0-9]{3,20}$", message = "Keywords are 3–20 letters or numbers, no spaces") String> keywords,
            @NotEmpty(message = "Add at least one sender to watch")
            @Size(max = MAX_SENDERS, message = "Watch at most 10 senders")
            List<@Valid SenderDto> senders,
            @NotNull(message = "Pick how often to check") Integer intervalMinutes) {
    }

    /**
     * @param available       false if the server isn't set up for Gmail (no Google keys or GMAIL_TOKEN_KEY)
     * @param monitoring      connected, configured and being checked
     * @param monitoringSince the setup time: only email received after it is read
     * @param checkAvailableAt when "Check now" can be used again (null: now)
     */
    public record SettingsResponse(boolean available, GmailStatus status, boolean monitoring, String gmailAddress,
                                   Instant connectedAt, Instant monitoringSince, Instant lastSyncAt, Instant lastSuccessAt,
                                   Instant nextSyncAt, String lastError, Integer lastRunCredited, Integer lastRunReview,
                                   List<String> keywords, List<SenderDto> senders, int intervalMinutes,
                                   List<Integer> intervalOptions, BigDecimal maxAutoAmount, Instant checkAvailableAt,
                                   long reviewCount) {
    }

    public record ConnectResponse(String authorizationUrl) {
    }

    /** One looked-at email, for the review list and recent activity. Never includes the email body. */
    public record MessageView(Long id, Instant receivedAt, String sender, String subject, MessageOutcome outcome,
                              ReviewReason reason, String detail, BigDecimal amount, String username,
                              Long colleagueId, String colleagueName, Long paymentId, PaymentMethod method,
                              String gmailUrl) {
    }

    public record Activity(List<MessageView> review, List<MessageView> recent) {
    }

    public record ReviewCount(long count) {
    }

    /** What a payer's "I've paid, check now" found for them. Says nothing about anyone else's mail. */
    public enum PayerCheckOutcome {RECORDED, PENDING_REVIEW, NOT_FOUND}

    public record PayerCheckResponse(PayerCheckOutcome outcome, BigDecimal amount, Instant checkAvailableAt) {
    }
}
