package com.progress.lunchledger.paymentqr;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class PaymentQrDtos {

    private PaymentQrDtos() {
    }

    public record QrCodeRequest(
            @NotBlank(message = "Give the QR code a label, e.g. eSewa") @Size(max = 60, message = "Label can be at most 60 characters") String label,
            @Size(max = 500, message = "Details can be at most 500 characters") String details) {
    }

    /** The image itself is at {@code GET /api/payment-qr/{id}/image}. */
    public record QrCodeResponse(Long id, String label, String details, String contentType, int sizeBytes, Instant createdAt) {
        static QrCodeResponse of(PaymentQrCode q) {
            return new QrCodeResponse(q.getId(), q.getLabel(), q.getDetails(), q.getContentType(), q.getSizeBytes(), q.getCreatedAt());
        }
    }

    public record QrImage(byte[] bytes, String contentType) {
    }
}
