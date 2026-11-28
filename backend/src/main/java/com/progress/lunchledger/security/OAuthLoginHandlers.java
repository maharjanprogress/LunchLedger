package com.progress.lunchledger.security;

import com.progress.lunchledger.auth.AccountService;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.user.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;

/** After OAuth login, hand the SPA a JWT via the URL fragment (never sent to servers or logs). */
@Slf4j
@Component
@RequiredArgsConstructor
public class OAuthLoginHandlers {

    private final AccountService accountService;
    private final JwtService jwtService;
    private final AppProperties props;

    public AuthenticationSuccessHandler successHandler() {
        return (HttpServletRequest request, HttpServletResponse response, Authentication authentication) -> {
            clearSession(request);
            OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
            try {
                User user = accountService.findOrCreateOAuthUser(
                        token.getAuthorizedClientRegistrationId(), token.getPrincipal().getAttributes());
                String jwt = jwtService.issue(user);
                response.sendRedirect(props.frontendUrl() + "/auth/callback#token=" + jwt);
            } catch (ApiException e) {
                redirectWithError(response, e.getMessage());
            }
        };
    }

    public AuthenticationFailureHandler failureHandler() {
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) -> {
            log.warn("OAuth login failed: {}", exception.getMessage());
            clearSession(request);
            redirectWithError(response, "Sign-in with the provider failed. Please try again.");
        };
    }

    private void redirectWithError(HttpServletResponse response, String message) throws IOException {
        String url = UriComponentsBuilder.fromUriString(props.frontendUrl() + "/login")
                .queryParam("oauthError", message)
                .encode()
                .toUriString();
        response.sendRedirect(url);
    }

    private static void clearSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
