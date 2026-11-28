package com.progress.lunchledger.security;

import com.progress.lunchledger.config.AppProperties;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Builds OAuth client registrations only for providers whose keys are set, so the app
 * still starts (with OAuth buttons hidden) while the keys in .env are placeholders.
 */
@Component
public class OAuthClientsConfig {

    public static final String GOOGLE = "google";
    public static final String GITHUB = "github";

    private final List<ClientRegistration> registrations = new ArrayList<>();

    public OAuthClientsConfig(AppProperties props) {
        AppProperties.Client google = props.oauth().google();
        if (google != null && google.isConfigured()) {
            registrations.add(CommonOAuth2Provider.GOOGLE.getBuilder(GOOGLE)
                    .clientId(google.clientId())
                    .clientSecret(google.clientSecret())
                    // Plain OAuth2 (no "openid") so Google and GitHub share one user-info code path.
                    .scope("profile", "email")
                    .build());
        }
        AppProperties.Client github = props.oauth().github();
        if (github != null && github.isConfigured()) {
            registrations.add(CommonOAuth2Provider.GITHUB.getBuilder(GITHUB)
                    .clientId(github.clientId())
                    .clientSecret(github.clientSecret())
                    .scope("read:user", "user:email")
                    .build());
        }
    }

    public List<String> enabledProviders() {
        return registrations.stream().map(ClientRegistration::getRegistrationId).toList();
    }

    public Optional<InMemoryClientRegistrationRepository> repository() {
        return registrations.isEmpty() ? Optional.empty() : Optional.of(new InMemoryClientRegistrationRepository(registrations));
    }
}
