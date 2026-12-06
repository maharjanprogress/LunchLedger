package com.progress.lunchledger.handover;

import com.progress.lunchledger.common.Money;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class HandoverDtos {

    private HandoverDtos() {
    }

    public record PartRequest(
            @NotNull(message = "Pick who takes this part") Long colleagueId,
            @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Each amount must be more than 0")
            @Digits(integer = 10, fraction = 2, message = "Amounts can have at most 2 decimal places") BigDecimal amount) {
    }

    /** {@code fromColleagueId} can't change once a handover exists. */
    public record HandoverRequest(
            @NotNull(message = "Pick whose tab to hand over") Long fromColleagueId,
            LocalDate handedOn,
            @Size(max = 500) String note,
            @NotEmpty(message = "Add at least one person to take it over") @Size(max = 50) List<@Valid PartRequest> parts) {
    }

    public record PartResponse(Long colleagueId, String name, boolean self, boolean archived, BigDecimal amount) {
    }

    /** {@code lunchId} is set for a handover made on a lunch, which only the lunch editor changes. */
    public record HandoverResponse(Long id, Long fromColleagueId, String fromName, LocalDate handedOn, String note,
                                   BigDecimal total, List<PartResponse> parts, Long lunchId) {
        static HandoverResponse of(Handover h) {
            List<PartResponse> parts = h.getParts().stream()
                    .map(p -> new PartResponse(p.getColleague().getId(), p.getColleague().getName(), p.getColleague().isSelf(),
                            p.getColleague().isArchived(), p.getAmount()))
                    .toList();
            return new HandoverResponse(h.getId(), h.getFromColleague().getId(), h.getFromColleague().getName(),
                    h.getHandedOn(), h.getNote(), Money.of(h.total()), parts,
                    h.getLunch() == null ? null : h.getLunch().getId());
        }
    }
}
