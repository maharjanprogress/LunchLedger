package com.progress.lunchledger.paymentqr;

import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrCodeRequest;
import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrCodeResponse;
import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrImage;
import com.progress.lunchledger.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/api/payment-qr")
@RequiredArgsConstructor
public class PaymentQrController {

    private final PaymentQrService service;
    private final CurrentUser me;

    @GetMapping
    public List<QrCodeResponse> list() {
        return service.list(me.id());
    }

    /** multipart/form-data: {@code file}, {@code label}, optional {@code details}. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public QrCodeResponse create(@Valid @ModelAttribute QrCodeRequest req, @RequestPart("file") MultipartFile file) {
        return service.create(me.id(), req, file);
    }

    @PutMapping("/{id}")
    public QrCodeResponse update(@PathVariable Long id, @Valid @RequestBody QrCodeRequest req) {
        return service.update(me.id(), id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(me.id(), id);
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable Long id) {
        QrImage img = service.image(me.id(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(img.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", "inline")
                .body(img.bytes());
    }
}
