package com.progress.lunchledger.auth.code;

import com.progress.lunchledger.config.AppProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Makes 6-digit codes and the keyed hash stored in their place. A 6-digit code has only a million
 * values, so a plain hash would be reversed in a moment; the HMAC key (derived from the JWT secret)
 * keeps a leaked database row from revealing its code. The hash also covers the purpose and address,
 * so a code only works for what it was sent for.
 */
@Component
public class CodeHasher {

    private static final int CODE_DIGITS = 6;
    private static final int CODE_RANGE = 1_000_000;

    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    public CodeHasher(AppProperties props) {
        try {
            byte[] material = MessageDigest.getInstance("SHA-256")
                    .digest(("email-code:" + props.jwt().secret()).getBytes(StandardCharsets.UTF_8));
            this.key = new SecretKeySpec(material, "HmacSHA256");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String newCode() {
        return String.format("%0" + CODE_DIGITS + "d", random.nextInt(CODE_RANGE));
    }

    public String hash(EmailCodePurpose purpose, String email, String code) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] out = mac.doFinal((purpose.name() + "\n" + email + "\n" + code).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Constant-time comparison of a typed code against the stored hash. */
    public boolean matches(EmailCodePurpose purpose, String email, String code, String storedHash) {
        byte[] typed = hash(purpose, email, code).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(typed, storedHash.getBytes(StandardCharsets.US_ASCII));
    }
}
