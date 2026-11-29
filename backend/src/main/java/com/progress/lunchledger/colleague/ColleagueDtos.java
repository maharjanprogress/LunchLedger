package com.progress.lunchledger.colleague;

import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.user.UserSummary;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ColleagueDtos {

    private ColleagueDtos() {
    }

    public record ColleagueRequest(
            @NotBlank(message = "Name is required") @Size(max = 120) String name,
            @Size(max = 1000) String notes,
            Boolean regular) {
    }

    public record LinkRequest(@NotNull(message = "Pick a friend") Long userId) {
    }

    public record ColleagueResponse(Long id, String name, String notes, boolean regular, boolean self,
                                    boolean archived, UserSummary linkedUser, Totals totals) {
        static ColleagueResponse of(Colleague c, Totals totals) {
            return new ColleagueResponse(c.getId(), c.getName(), c.getNotes(), c.isRegular(), c.isSelf(),
                    c.isArchived(), UserSummary.of(c.getLinkedUser()), totals);
        }
    }

    public record ColleagueLedger(ColleagueResponse colleague, Ledger ledger) {
    }
}
