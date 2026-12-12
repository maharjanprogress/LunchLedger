package com.progress.lunchledger.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record PaymentRequest(
            @NotNull(message = "Pick who paid") Long colleagueId,
            @NotNull(message = "Amount is required") @DecimalMin(value = "0.01", message = "Amount must be more than 0")
            @Digits(integer = 10, fraction = 2, message = "Amount can have at most 2 decimal places") BigDecimal amount,
            LocalDate paidOn,
            PaymentMethod method,
            @Size(max = 500) String note) {
    }

    public record PaymentResponse(Long id, Long colleagueId, String colleagueName, BigDecimal amount, LocalDate paidOn,
                                  PaymentMethod method, String note, PaymentSource source, Instant createdAt) {
        public static PaymentResponse of(Payment p) {
            return new PaymentResponse(p.getId(), p.getColleague().getId(), p.getColleague().getName(), p.getAmount(),
                    p.getPaidOn(), p.getMethod(), p.getNote(), p.getSource(), p.getCreatedAt());
        }
    }
}
