package com.progress.lunchledger.paymentqr;

import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrCodeRequest;
import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrCodeResponse;
import com.progress.lunchledger.paymentqr.PaymentQrDtos.QrImage;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * Owners upload QR images; people they've linked to a colleague entry (anyone with a tab with them)
 * can view them to pay.
 */
@Service
@RequiredArgsConstructor
public class PaymentQrService {

    public static final int MAX_PER_USER = 5;
    public static final int MAX_BYTES = 1024 * 1024;

    private final PaymentQrRepository qrCodes;
    private final UserRepository users;
    private final ColleagueRepository colleagues;
    private final QrImageStore store;

    @Transactional(readOnly = true)
    public List<QrCodeResponse> list(Long ownerId) {
        return qrCodes.findByOwner(ownerId).stream().map(QrCodeResponse::of).toList();
    }

    /** QR codes {@code viewerId} may see for {@code ownerId}: all of them if the viewer has a tab with the owner. */
    @Transactional(readOnly = true)
    public List<QrCodeResponse> visibleTo(Long viewerId, Long ownerId) {
        return canView(viewerId, ownerId) ? list(ownerId) : List.of();
    }

    @Transactional
    public QrCodeResponse create(Long ownerId, QrCodeRequest req, MultipartFile file) {
        if (qrCodes.countByOwner(ownerId) >= MAX_PER_USER) {
            throw ApiException.badRequest("You can add up to " + MAX_PER_USER + " QR codes. Remove one first.");
        }
        byte[] bytes = readUpload(file);
        ImageType type = ImageType.sniff(bytes)
                .orElseThrow(() -> ApiException.badRequest("That file isn't a PNG, JPEG or WebP image"));

        String key = store.save(bytes, type);
        // If the row doesn't commit, don't leave the file behind.
        afterRollback(() -> store.delete(key));

        PaymentQrCode q = new PaymentQrCode();
        q.setOwner(users.getReferenceById(ownerId));
        apply(q, req);
        q.setContentType(type.contentType());
        q.setSizeBytes(bytes.length);
        q.setStorageKey(key);
        qrCodes.save(q);
        return QrCodeResponse.of(q);
    }

    @Transactional
    public QrCodeResponse update(Long ownerId, Long id, QrCodeRequest req) {
        PaymentQrCode q = owned(ownerId, id);
        apply(q, req);
        return QrCodeResponse.of(q);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        PaymentQrCode q = owned(ownerId, id);
        String key = q.getStorageKey();
        qrCodes.delete(q);
        afterCommit(() -> store.delete(key));
    }

    /** The owner, or anyone with a tab with the owner. Others get 404, as if it didn't exist. */
    @Transactional(readOnly = true)
    public QrImage image(Long viewerId, Long id) {
        PaymentQrCode q = qrCodes.findWithOwner(id).orElseThrow(() -> ApiException.notFound("QR code"));
        if (!canView(viewerId, q.getOwner().getId())) {
            throw ApiException.notFound("QR code");
        }
        return new QrImage(store.read(q.getStorageKey()), q.getContentType());
    }

    private boolean canView(Long viewerId, Long ownerId) {
        return viewerId.equals(ownerId)
                || colleagues.findByOwnerAndLinkedUser(ownerId, viewerId).filter(c -> !c.isSelf()).isPresent();
    }

    private PaymentQrCode owned(Long ownerId, Long id) {
        return qrCodes.findOwned(id, ownerId).orElseThrow(() -> ApiException.notFound("QR code"));
    }

    private static void apply(PaymentQrCode q, QrCodeRequest req) {
        q.setLabel(req.label().trim());
        q.setDetails(req.details() == null || req.details().isBlank() ? null : req.details().trim());
    }

    private static byte[] readUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Choose an image to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("Images can be at most 1 MB");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw ApiException.badRequest("Couldn't read the uploaded image");
        }
    }

    private static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }

    private static void afterRollback(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    action.run();
                }
            }
        });
    }
}
