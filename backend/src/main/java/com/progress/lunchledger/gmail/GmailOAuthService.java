package com.progress.lunchledger.gmail;

import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.gmail.api.GmailApi;
import com.progress.lunchledger.gmail.api.TokenGrant;
import com.progress.lunchledger.user.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * The separate "allow LunchLedger to read Gmail" authorization. Google sign-in is untouched: it never asks
 * for Gmail. This flow asks only for gmail.readonly, with offline access so a refresh token comes back.
 *
 * <p>It starts from an authenticated API call, which stores a single-use state (hashed) in the database
 * together with a PKCE verifier and the hash of a random value put in an HttpOnly cookie. The callback
 * must bring back both the state and that cookie, so a consent link started in someone else's account
 * can't attach your Gmail to theirs.
 */
@Slf4j
@Service
public class GmailOAuthService {

    public static final String CALLBACK_PATH = "/api/gmail/oauth/callback";
    public static final String COOKIE = "ll_gmail_oauth";
    public static final Duration STATE_TTL = Duration.ofMinutes(10);

    private final GmailOAuthStateRepository states;
    private final GmailConnectionRepository connections;
    private final UserRepository users;
    private final GmailLeases leases;
    private final GmailApi api;
    private final TokenCipher cipher;
    private final GmailFeature feature;
    private final AppProperties props;
    private final TransactionTemplate tx;
    private final SecureRandom random = new SecureRandom();

    public GmailOAuthService(GmailOAuthStateRepository states, GmailConnectionRepository connections, UserRepository users,
                             GmailLeases leases, GmailApi api, TokenCipher cipher, GmailFeature feature,
                             AppProperties props, PlatformTransactionManager txm) {
        this.states = states;
        this.connections = connections;
        this.users = users;
        this.leases = leases;
        this.api = api;
        this.cipher = cipher;
        this.feature = feature;
        this.props = props;
        this.tx = new TransactionTemplate(txm);
    }

    /** @param browserNonce goes into the HttpOnly cookie */
    public record Start(String authorizationUrl, String browserNonce) {
    }

    public Start start(Long userId) {
        feature.require();
        String state = randomToken(32);
        String nonce = randomToken(32);
        String verifier = randomToken(48);
        tx.executeWithoutResult(t -> {
            states.deleteExpired(Instant.now());
            states.save(new GmailOAuthState(sha256(state), userId, sha256(nonce), verifier, Instant.now().plus(STATE_TTL)));
        });
        return new Start(api.authorizationUrl(redirectUri(), state, challenge(verifier)), nonce);
    }

    /** Finishes the flow and returns where to send the browser: Payment settings, with a result. */
    public String complete(String code, String state, String error, String browserNonce) {
        if (state == null || state.isBlank()) {
            return failure("Connecting Gmail didn't finish. Please try again.");
        }
        GmailOAuthState s = tx.execute(t -> {
            String hash = sha256(state);
            GmailOAuthState found = states.findById(hash).orElse(null);
            // Delete first: a state works once, even if this attempt fails further down.
            return found != null && states.consume(hash) == 1 ? found : null;
        });
        if (s == null || s.getExpiresAt().isBefore(Instant.now())) {
            return failure("That Gmail link expired or was already used. Start again from Payment settings.");
        }
        if (browserNonce == null || !MessageDigest.isEqual(sha256(browserNonce).getBytes(StandardCharsets.US_ASCII),
                s.getBrowserHash().getBytes(StandardCharsets.US_ASCII))) {
            return failure("Finish connecting Gmail in the same browser you started in.");
        }
        if (error != null && !error.isBlank()) {
            return failure("access_denied".equals(error)
                    ? "Gmail access wasn't allowed, so nothing changed."
                    : "Google couldn't connect Gmail. Please try again.");
        }
        if (code == null || code.isBlank()) {
            return failure("Connecting Gmail didn't finish. Please try again.");
        }
        if (!feature.available()) {
            return failure("Gmail payment tracking isn't set up on this server.");
        }

        TokenGrant grant;
        try {
            grant = api.exchangeCode(code, s.getCodeVerifier(), redirectUri());
        } catch (RuntimeException e) {
            log.warn("Gmail code exchange failed for user {}: {}", s.getUserId(), e.getMessage());
            return failure("Google couldn't confirm Gmail access. Please try again.");
        }
        if (!grant.scopes().contains(GmailApi.SCOPE)) {
            revokeQuietly(grant);
            return failure("LunchLedger needs permission to read your email. Tick that box on Google's screen and try again.");
        }
        if (grant.refreshToken() == null || grant.refreshToken().isBlank()) {
            revokeQuietly(grant);
            return failure("Google didn't grant lasting access. Please try again.");
        }
        String address;
        try {
            address = api.profileEmail(grant.accessToken()).toLowerCase(Locale.ROOT);
        } catch (RuntimeException e) {
            revokeQuietly(grant);
            log.warn("Gmail profile lookup failed for user {}: {}", s.getUserId(), e.getMessage());
            return failure("That Google account doesn't seem to have Gmail. Try another account.");
        }

        String toRevoke = tx.execute(t -> save(s.getUserId(), address, grant.refreshToken()));
        if (toRevoke != null) {
            api.revoke(toRevoke);
        }
        log.info("User {} connected Gmail", s.getUserId());
        return settingsUrl("gmail", "connected");
    }

    /** Stores the new grant. Returns an older grant for a different Google account, to revoke. */
    private String save(Long userId, String address, String refreshToken) {
        GmailConnection c = connections.findByUserId(userId).orElseGet(() -> {
            GmailConnection n = new GmailConnection();
            n.setUser(users.getReferenceById(userId));
            n.getKeywords().add(GmailDtos.DEFAULT_KEYWORD);
            return n;
        });
        String oldToken = null;
        boolean sameInbox = address.equalsIgnoreCase(c.getGmailAddress());
        if (c.getRefreshTokenEnc() != null && !sameInbox) {
            // Revoking a grant for the same Google account would also revoke the new one; only revoke others.
            try {
                oldToken = cipher.decrypt(c.getRefreshTokenEnc(), userId);
            } catch (IllegalStateException ignored) {
                // unreadable: nothing to revoke
            }
        }
        Instant now = Instant.now();
        if (!sameInbox) {
            // A different mailbox: start fresh rather than catching up on someone else's history.
            c.setMonitoringSince(null);
            c.setSyncCursor(null);
        }
        c.setStatus(GmailStatus.ACTIVE);
        c.setGmailAddress(address);
        c.setRefreshTokenEnc(cipher.encrypt(refreshToken, userId));
        c.setConnectedAt(now);
        c.setLastError(null);
        c.setFailureCount(0);
        if (c.getMonitoringSince() == null && !c.getSenders().isEmpty()) {
            c.setMonitoringSince(now);
            c.setSyncCursor(now);
        }
        // Check soon: the first run confirms access works, and after a reconnect it catches up.
        c.setNextSyncAt(c.getMonitoringSince() == null ? null : now);
        connections.save(c);
        return oldToken;
    }

    /** Explicit disconnect: revoke at Google, forget the token and the setup time. Settings are kept. */
    public void disconnect(Long userId) {
        String token = tx.execute(t -> connections.findByUserId(userId).map(c -> {
            String plain = null;
            if (c.getRefreshTokenEnc() != null) {
                try {
                    plain = cipher.decrypt(c.getRefreshTokenEnc(), userId);
                } catch (IllegalStateException ignored) {
                    // nothing usable to revoke
                }
            }
            c.setStatus(GmailStatus.DISCONNECTED);
            c.setRefreshTokenEnc(null);
            c.setGmailAddress(null);
            c.setConnectedAt(null);
            c.setMonitoringSince(null);
            c.setSyncCursor(null);
            c.setNextSyncAt(null);
            c.setLastError(null);
            c.setFailureCount(0);
            connections.flush();
            leases.clear(c.getId());
            return plain;
        }).orElse(null));
        if (token != null) {
            api.revoke(token);
        }
        log.info("User {} disconnected Gmail", userId);
    }

    public boolean secureCookie() {
        return props.frontendUrl() != null && props.frontendUrl().startsWith("https://");
    }

    String redirectUri() {
        return props.frontendUrl().replaceAll("/+$", "") + CALLBACK_PATH;
    }

    private String failure(String message) {
        return settingsUrl("gmailError", message);
    }

    private String settingsUrl(String param, String value) {
        return UriComponentsBuilder.fromUriString(props.frontendUrl().replaceAll("/+$", "") + "/settings/payments")
                .queryParam(param, value).encode().toUriString();
    }

    private void revokeQuietly(TokenGrant grant) {
        api.revoke(grant.refreshToken() != null ? grant.refreshToken() : grant.accessToken());
    }

    private String randomToken(int bytes) {
        byte[] b = new byte[bytes];
        random.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String sha256(String s) {
        return HexFormat.of().formatHex(TokenCipher.sha256(s));
    }

    static String challenge(String verifier) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(TokenCipher.sha256(verifier));
    }
}
