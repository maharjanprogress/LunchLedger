package com.progress.lunchledger.auth.code;

import com.progress.lunchledger.auth.AccountService;
import com.progress.lunchledger.auth.AuthDtos.CodeSentResponse;
import com.progress.lunchledger.auth.AuthDtos.ForgotPasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.RegisterRequest;
import com.progress.lunchledger.auth.AuthDtos.ResendCodeRequest;
import com.progress.lunchledger.auth.AuthDtos.ResetPasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.VerifyRegistrationRequest;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.user.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

/**
 * Sign-up verification and password reset by a 6-digit code sent to the user's email.
 *
 * <p>Sign-up: the form's details wait with the code, and the account is only created once the code is
 * entered, so an unverified sign-up never holds a username or email. Password reset: the code goes to
 * the account's email; the answer to "send me a code" is the same whether or not the account exists.
 *
 * <p>Only the newest code for an address and purpose works. A code is voided after too many wrong tries,
 * and an address gets at most one code per resend wait and a few per hour.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailCodeService {

    private static final Duration SEND_WINDOW = Duration.ofHours(1);
    static final String RESET_FAILED =
            "That code isn't right or has expired. Check the latest email, or ask for a new code.";

    private final EmailCodeRepository codes;
    private final AccountService accounts;
    private final CodeHasher hasher;
    private final CodeEmails emails;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;
    private final Clock clock;

    // ------------------------------------------------------------------ sign-up

    /** Checks the details and emails a code; the account is created by {@link #completeRegistration}. */
    @Transactional
    public CodeSentResponse startRegistration(RegisterRequest req) {
        String username = req.username().trim();
        String email = normalize(req.email());
        accounts.requireAvailable(username, email);
        Instant now = clock.instant();
        requireCanSend(email, now);

        EmailCode c = new EmailCode();
        c.setUsername(username);
        c.setFullName(req.fullName().trim());
        c.setPasswordHash(passwordEncoder.encode(req.password()));
        String code = issue(c, EmailCodePurpose.REGISTER, email, now);
        emails.sendVerification(email, c.getFullName(), code, c.getExpiresAt());
        return sent(email);
    }

    /** A new code for a sign-up started earlier (the old one stops working). */
    @Transactional
    public CodeSentResponse resendRegistration(ResendCodeRequest req) {
        String email = normalize(req.email());
        Instant now = clock.instant();
        EmailCode last = codes.findLatestForUpdate(email, EmailCodePurpose.REGISTER)
                .filter(c -> c.getUsername() != null)
                .orElseThrow(() -> ApiException.badRequest("This sign-up has expired. Please fill in the form again."));
        accounts.requireAvailable(last.getUsername(), email);
        requireCanSend(email, now);

        EmailCode c = new EmailCode();
        c.setUsername(last.getUsername());
        c.setFullName(last.getFullName());
        c.setPasswordHash(last.getPasswordHash());
        String code = issue(c, EmailCodePurpose.REGISTER, email, now);
        emails.sendVerification(email, c.getFullName(), code, c.getExpiresAt());
        return sent(email);
    }

    /** Creates the account if the code is right. A wrong try is counted even though this throws. */
    @Transactional(noRollbackFor = ApiException.class)
    public User completeRegistration(VerifyRegistrationRequest req) {
        String email = normalize(req.email());
        Instant now = clock.instant();
        EmailCode c = codes.findLatestForUpdate(email, EmailCodePurpose.REGISTER).orElse(null);
        switch (check(c, req.code(), now)) {
            case CLOSED -> throw ApiException.badRequest(
                    "That code has expired or a newer one was sent. Ask for a new code.");
            case VOIDED -> throw ApiException.badRequest("Too many wrong tries. Ask for a new code.");
            case WRONG -> {
                int left = props.emailCodes().maxAttempts() - c.getAttempts();
                throw ApiException.badRequest("That code isn't right. " + left + (left == 1 ? " try" : " tries") + " left.");
            }
            case OK -> {
                // handled below
            }
        }
        // Someone may have taken the username (or registered the email) while this code was on its way.
        accounts.requireAvailable(c.getUsername(), email);
        c.setClosedAt(now);
        return accounts.createUser(c.getUsername(), email, c.getFullName(), c.getPasswordHash(), null);
    }

    // ------------------------------------------------------------------ password reset

    /**
     * Emails a reset code if the username or email belongs to an account. The answer never says whether
     * it does: an unknown account, or one that has had too many codes, quietly gets no email.
     */
    @Transactional
    public CodeSentResponse requestPasswordReset(ForgotPasswordRequest req) {
        CodeSentResponse answer = sent(null);
        User user = accounts.findByIdentifier(req.identifier()).orElse(null);
        if (user == null) {
            log.info("Password reset asked for an account that doesn't exist");
            return answer;
        }
        String email = normalize(user.getEmail());
        Instant now = clock.instant();
        Optional<String> blocked = sendBlockedReason(email, now);
        if (blocked.isPresent()) {
            log.info("Not sending a password reset code to user {}: {}", user.getId(), blocked.get());
            return answer;
        }

        EmailCode c = new EmailCode();
        c.setUser(user);
        String code = issue(c, EmailCodePurpose.PASSWORD_RESET, email, now);
        emails.sendPasswordReset(email, user.getFullName(), user.getUsername(), code, c.getExpiresAt());
        return answer;
    }

    /**
     * Sets the new password if the code is right, and signs the account out everywhere else. Every failure
     * gets the same message, so this can't be used to find out which accounts exist.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public User resetPassword(ResetPasswordRequest req) {
        Instant now = clock.instant();
        User user = accounts.findByIdentifier(req.identifier()).orElse(null);
        EmailCode c = user == null ? null : codes.findLatestForUpdate(normalize(user.getEmail()), EmailCodePurpose.PASSWORD_RESET)
                .filter(code -> code.getUser() != null && code.getUser().getId().equals(user.getId()))
                .orElse(null);
        if (check(c, req.code(), now) != Check.OK) {
            throw ApiException.badRequest(RESET_FAILED);
        }
        c.setClosedAt(now);
        accounts.setPassword(user, req.newPassword());
        return user;
    }

    // ------------------------------------------------------------------ shared

    enum Check { OK, WRONG, VOIDED, CLOSED }

    /** Compares a typed code with {@code c}. A wrong try is counted, and the last allowed one voids the code. */
    private Check check(EmailCode c, String typed, Instant now) {
        if (c == null || !c.isOpen(now)) {
            return Check.CLOSED;
        }
        if (hasher.matches(c.getPurpose(), c.getEmail(), typed.trim(), c.getCodeHash())) {
            return Check.OK;
        }
        c.setAttempts(c.getAttempts() + 1);
        if (c.getAttempts() >= props.emailCodes().maxAttempts()) {
            c.setClosedAt(now);
            return Check.VOIDED;
        }
        return Check.WRONG;
    }

    /** Closes older codes of this kind for {@code email}, then saves {@code c} with a new code and returns it. */
    private String issue(EmailCode c, EmailCodePurpose purpose, String email, Instant now) {
        codes.closeOpen(email, purpose, now);
        String code = hasher.newCode();
        c.setPurpose(purpose);
        c.setEmail(email);
        c.setCodeHash(hasher.hash(purpose, email, code));
        c.setCreatedAt(now);
        c.setExpiresAt(now.plus(props.emailCodes().ttl()));
        codes.save(c);
        return code;
    }

    private void requireCanSend(String email, Instant now) {
        sendBlockedReason(email, now).ifPresent(reason -> {
            throw ApiException.tooManyRequests(reason);
        });
    }

    /** Empty if a code may be sent to {@code email} now; otherwise why not. */
    Optional<String> sendBlockedReason(String email, Instant now) {
        AppProperties.EmailCodes cfg = props.emailCodes();
        Optional<Instant> last = codes.lastSentAt(email);
        if (last.isPresent()) {
            Duration left = cfg.resendWait().minus(Duration.between(last.get(), now));
            if (left.isPositive()) {
                long seconds = (left.toMillis() + 999) / 1000;
                return Optional.of("Please wait " + seconds + (seconds == 1 ? " second" : " seconds")
                        + " before asking for another code.");
            }
        }
        if (codes.countSentSince(email, now.minus(SEND_WINDOW)) >= cfg.maxPerHour()) {
            return Optional.of("Too many codes have been sent to this email. Please try again in an hour.");
        }
        return Optional.empty();
    }

    private CodeSentResponse sent(String email) {
        AppProperties.EmailCodes cfg = props.emailCodes();
        return new CodeSentResponse(email, cfg.ttl().toSeconds(), cfg.resendWait().toSeconds());
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
