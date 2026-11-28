package com.progress.lunchledger.security;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the OAuth profile. GitHub omits the email when it is private, so we fetch the
 * primary verified address from the /user/emails endpoint.
 */
@Component
public class LunchLedgerOAuth2UserService extends DefaultOAuth2UserService {

    private final RestClient github = RestClient.create("https://api.github.com");

    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) throws OAuth2AuthenticationException {
        OAuth2User user = super.loadUser(request);
        String registrationId = request.getClientRegistration().getRegistrationId();
        if (!OAuthClientsConfig.GITHUB.equals(registrationId) || user.getAttribute("email") != null) {
            return user;
        }

        Map<String, Object> attrs = new HashMap<>(user.getAttributes());
        try {
            List<Map<String, Object>> emails = github.get().uri("/user/emails")
                    .header("Authorization", "Bearer " + request.getAccessToken().getTokenValue())
                    .header("Accept", "application/vnd.github+json")
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
            if (emails != null) {
                emails.stream()
                        .filter(e -> Boolean.TRUE.equals(e.get("verified")))
                        .sorted((a, b) -> Boolean.compare(Boolean.TRUE.equals(b.get("primary")), Boolean.TRUE.equals(a.get("primary"))))
                        .map(e -> (String) e.get("email"))
                        .findFirst()
                        .ifPresent(email -> attrs.put("email", email));
            }
        } catch (Exception ignored) {
            // Fall through: the account service reports a missing email.
        }
        String nameAttr = request.getClientRegistration().getProviderDetails().getUserInfoEndpoint().getUserNameAttributeName();
        return new DefaultOAuth2User(user.getAuthorities(), attrs, nameAttr);
    }
}
