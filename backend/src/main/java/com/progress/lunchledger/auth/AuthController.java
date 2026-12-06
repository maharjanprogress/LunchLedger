package com.progress.lunchledger.auth;

import com.progress.lunchledger.auth.AuthDtos.AuthResponse;
import com.progress.lunchledger.auth.AuthDtos.ChangePasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.CodeSentResponse;
import com.progress.lunchledger.auth.AuthDtos.EmailPreferencesRequest;
import com.progress.lunchledger.auth.AuthDtos.ForgotPasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.LoginRequest;
import com.progress.lunchledger.auth.AuthDtos.MeResponse;
import com.progress.lunchledger.auth.AuthDtos.ProvidersResponse;
import com.progress.lunchledger.auth.AuthDtos.RegisterRequest;
import com.progress.lunchledger.auth.AuthDtos.ResendCodeRequest;
import com.progress.lunchledger.auth.AuthDtos.ResetPasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.UpdateProfileRequest;
import com.progress.lunchledger.auth.AuthDtos.VerifyRegistrationRequest;
import com.progress.lunchledger.auth.code.EmailCodeService;
import com.progress.lunchledger.security.CurrentUser;
import com.progress.lunchledger.security.JwtService;
import com.progress.lunchledger.security.OAuthClientsConfig;
import com.progress.lunchledger.user.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AccountService accounts;
    private final EmailCodeService emailCodes;
    private final JwtService jwt;
    private final CurrentUser currentUser;
    private final OAuthClientsConfig oauthClients;

    /** Step 1 of sign-up: checks the details and emails a code. Nothing is created yet. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CodeSentResponse register(@Valid @RequestBody RegisterRequest req) {
        return emailCodes.startRegistration(req);
    }

    @PostMapping("/register/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CodeSentResponse resendRegistrationCode(@Valid @RequestBody ResendCodeRequest req) {
        return emailCodes.resendRegistration(req);
    }

    /** Step 2 of sign-up: the code is right, so the account is created and signed in. */
    @PostMapping("/register/verify")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse verifyRegistration(@Valid @RequestBody VerifyRegistrationRequest req) {
        return signedIn(emailCodes.completeRegistration(req));
    }

    /** Emails a reset code if the account exists; the answer is the same either way. */
    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CodeSentResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        return emailCodes.requestPasswordReset(req);
    }

    /** Sets a new password with the emailed code, signs out other devices and signs this one in. */
    @PostMapping("/password/reset")
    public AuthResponse resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        return signedIn(emailCodes.resetPassword(req));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return signedIn(accounts.authenticate(req));
    }

    /** OAuth providers with keys configured; the login page only shows these buttons. */
    @GetMapping("/providers")
    public ProvidersResponse providers() {
        return new ProvidersResponse(oauthClients.enabledProviders());
    }

    @GetMapping("/me")
    public MeResponse me() {
        return accounts.me(currentUser.id());
    }

    @PutMapping("/me")
    public MeResponse updateMe(@Valid @RequestBody UpdateProfileRequest req) {
        return accounts.updateProfile(currentUser.id(), req);
    }

    @PutMapping("/me/emails")
    public MeResponse updateEmailPreferences(@Valid @RequestBody EmailPreferencesRequest req) {
        return accounts.updateEmailPreferences(currentUser.id(), req);
    }

    /** Other devices are signed out; this one gets a fresh token. */
    @PostMapping("/me/password")
    public AuthResponse changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        return signedIn(accounts.changePassword(currentUser.id(), req));
    }

    private AuthResponse signedIn(User u) {
        return new AuthResponse(jwt.issue(u), accounts.toMe(u));
    }
}
