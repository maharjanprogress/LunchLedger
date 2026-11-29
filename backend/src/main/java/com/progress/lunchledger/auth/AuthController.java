package com.progress.lunchledger.auth;

import com.progress.lunchledger.auth.AuthDtos.AuthResponse;
import com.progress.lunchledger.auth.AuthDtos.ChangePasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.LoginRequest;
import com.progress.lunchledger.auth.AuthDtos.MeResponse;
import com.progress.lunchledger.auth.AuthDtos.ProvidersResponse;
import com.progress.lunchledger.auth.AuthDtos.RegisterRequest;
import com.progress.lunchledger.auth.AuthDtos.UpdateProfileRequest;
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
    private final JwtService jwt;
    private final CurrentUser currentUser;
    private final OAuthClientsConfig oauthClients;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        User u = accounts.register(req);
        return new AuthResponse(jwt.issue(u), accounts.toMe(u));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        User u = accounts.authenticate(req);
        return new AuthResponse(jwt.issue(u), accounts.toMe(u));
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

    @PostMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        accounts.changePassword(currentUser.id(), req);
    }
}
