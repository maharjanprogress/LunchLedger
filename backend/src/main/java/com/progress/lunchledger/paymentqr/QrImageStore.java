package com.progress.lunchledger.paymentqr;

import com.progress.lunchledger.config.AppProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Keeps QR images as files under {@code <app.uploads.dir>/qr}. Names are random, never taken from the
 * upload, and every read checks the name's shape so a stored key can't point outside the folder. With
 * several application instances the folder must be shared (one Docker volume).
 */
@Slf4j
@Component
public class QrImageStore {

    private static final Pattern KEY = Pattern.compile("^[0-9a-f]{32}\\.(png|jpg|webp)$");

    private final Path root;

    public QrImageStore(AppProperties props) {
        String dir = props.uploads() == null || props.uploads().dir() == null || props.uploads().dir().isBlank()
                ? "./data/uploads" : props.uploads().dir();
        this.root = Path.of(dir).toAbsolutePath().normalize().resolve("qr");
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            log.warn("Can't create the QR upload folder {}: {}. Uploads will fail until it exists.", root, e.getMessage());
        }
    }

    /** Writes the image and returns its key. Written to a temporary file first, so readers never see half a file. */
    public String save(byte[] bytes, ImageType type) {
        String key = UUID.randomUUID().toString().replace("-", "") + "." + type.extension();
        try {
            Files.createDirectories(root);
            Path tmp = Files.createTempFile(root, "upload-", ".tmp");
            try {
                Files.write(tmp, bytes);
                move(tmp, root.resolve(key));
            } finally {
                Files.deleteIfExists(tmp);
            }
            return key;
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store QR image", e);
        }
    }

    public byte[] read(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read QR image " + key, e);
        }
    }

    /** Best effort: a leftover file is harmless, so failures are only logged. */
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Could not delete QR image {}: {}", key, e.getMessage());
        }
    }

    private Path resolve(String key) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Bad storage key");
        }
        return root.resolve(key);
    }

    private static void move(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
