package com.progress.lunchledger.lunch;

import com.progress.lunchledger.handover.HandoverDtos.PartRequest;
import com.progress.lunchledger.ledger.ShareStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class LunchDtos {

    private LunchDtos() {
    }

    public record LunchRequest(
            @NotNull(message = "Pick a restaurant") Long restaurantId,
            @NotNull(message = "Pick a date") LocalDate lunchDate,
            @Size(max = 500) String note,
            @NotEmpty(message = "Add at least one item") @Valid List<LunchLineRequest> items,
            @Size(max = 50) List<@Valid LunchHandoverRequest> handovers) {
    }

    /**
     * Part of {@code fromColleagueId}'s share of this lunch taken over by others (or "Me"). The giver must
     * have food on the lunch, and together the parts can't be more than their share.
     */
    public record LunchHandoverRequest(
            @NotNull(message = "Pick whose share to hand over") Long fromColleagueId,
            @NotEmpty(message = "Add at least one person to take it over") @Size(max = 50) List<@Valid PartRequest> parts) {
    }

    /**
     * A menu line sends {@code foodItemId}; name and price default to the menu's current values.
     * A custom one-off line omits {@code foodItemId} and must send {@code itemName} and {@code unitPrice}.
     */
    public record LunchLineRequest(
            @NotNull(message = "Each item needs a person") Long colleagueId,
            Long foodItemId,
            @Size(max = 120) String itemName,
            @DecimalMin(value = "0.00", message = "Price can't be negative")
            @Digits(integer = 10, fraction = 2, message = "Price can have at most 2 decimal places") BigDecimal unitPrice,
            @NotNull(message = "Quantity is required") @Min(value = 1, message = "Quantity must be at least 1")
            @Max(value = 999, message = "Quantity is too large") Integer quantity) {
    }

    public enum LunchStatus {SETTLED, PARTIAL, PENDING}

    public record LunchSummary(Long id, LocalDate lunchDate, Long restaurantId, String restaurantName, String note,
                               BigDecimal total, BigDecimal outstanding, long itemCount, long participantCount,
                               LunchStatus status) {
    }

    public record LineResponse(Long id, Long foodItemId, String itemName, BigDecimal unitPrice, int quantity,
                               BigDecimal lineTotal) {
    }

    /**
     * @param amount     what their food came to
     * @param handedOver how much of it others took over on this lunch; {@code paidAmount} includes it
     */
    public record ParticipantResponse(Long colleagueId, String name, boolean self, boolean archived,
                                      BigDecimal amount, BigDecimal handedOver, BigDecimal paidAmount, ShareStatus status,
                                      List<LineResponse> items) {
    }

    /** A taker's part: {@code paidAmount}/{@code status} are how far the taker's own payments have reached it. */
    public record TakerResponse(Long colleagueId, String name, boolean self, boolean archived, BigDecimal amount,
                                BigDecimal paidAmount, ShareStatus status) {
    }

    public record LunchHandoverResponse(Long id, Long fromColleagueId, String fromName, boolean fromSelf,
                                        BigDecimal total, List<TakerResponse> parts) {
    }

    /** {@code outstanding} and {@code status} also count the parts others took over on this lunch. */
    public record LunchDetail(Long id, LocalDate lunchDate, Long restaurantId, String restaurantName, String note,
                              BigDecimal total, BigDecimal outstanding, LunchStatus status,
                              List<ParticipantResponse> participants, List<LunchHandoverResponse> handovers) {
    }
}
