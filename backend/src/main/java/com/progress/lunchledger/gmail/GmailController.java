package com.progress.lunchledger.gmail;

import com.progress.lunchledger.gmail.GmailDtos.Activity;
import com.progress.lunchledger.gmail.GmailDtos.ConnectResponse;
import com.progress.lunchledger.gmail.GmailDtos.ReviewCount;
import com.progress.lunchledger.gmail.GmailDtos.SettingsRequest;
import com.progress.lunchledger.gmail.GmailDtos.SettingsResponse;
import com.progress.lunchledger.payment.PaymentDtos.PaymentRequest;
import com.progress.lunchledger.payment.PaymentDtos.PaymentResponse;
import com.progress.lunchledger.security.CurrentUser;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.Duration;

@RestController
@RequestMapping("/api/gmail")
@RequiredArgsConstructor
public class GmailController {

    private final GmailSettingsService settings;
    private final GmailOAuthService oauth;
    private final GmailSyncService sync;
    private final CurrentUser me;

    @GetMapping
    public SettingsResponse get() {
        return settings.get(me.id());
    }

    @PutMapping("/settings")
    public SettingsResponse update(@Valid @RequestBody SettingsRequest req) {
        return settings.update(me.id(), req);
    }

    /** Starts the Gmail authorization. The browser then goes to the returned Google URL. */
    @PostMapping("/connect")
    public ConnectResponse connect(HttpServletResponse response) {
        GmailOAuthService.Start start = oauth.start(me.id());
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(start.browserNonce(), GmailOAuthService.STATE_TTL).toString());
        return new ConnectResponse(start.authorizationUrl());
    }

    /** Google redirects the browser here. Public: the state and the cookie identify the user. */
    @GetMapping("/oauth/callback")
    public void callback(@RequestParam(required = false) String code, @RequestParam(required = false) String state,
                         @RequestParam(required = false) String error,
                         @CookieValue(name = GmailOAuthService.COOKIE, required = false) String browserNonce,
                         HttpServletResponse response) throws IOException {
        String target = oauth.complete(code, state, error, browserNonce);
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.sendRedirect(target);
    }

    @DeleteMapping("/connection")
    public SettingsResponse disconnect() {
        oauth.disconnect(me.id());
        return settings.get(me.id());
    }

    /** "Check now" for the owner. Shares its cooldown with payers' checks. */
    @PostMapping("/sync")
    public SettingsResponse syncNow() {
        sync.runManual(settings.monitoredConnectionId(me.id()));
        return settings.get(me.id());
    }

    @GetMapping("/messages")
    public Activity activity() {
        return settings.activity(me.id());
    }

    @GetMapping("/review/count")
    public ReviewCount reviewCount() {
        return new ReviewCount(settings.reviewCount(me.id()));
    }

    @PostMapping("/review/{id}/record")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse record(@PathVariable Long id, @Valid @RequestBody PaymentRequest req) {
        return settings.recordFromReview(me.id(), id, req);
    }

    @PostMapping("/review/{id}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dismiss(@PathVariable Long id) {
        settings.dismiss(me.id(), id);
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(GmailOAuthService.COOKIE, value)
                .httpOnly(true)
                .secure(oauth.secureCookie())
                .sameSite("Lax")
                .path(GmailOAuthService.CALLBACK_PATH)
                .maxAge(maxAge)
                .build();
    }
}
