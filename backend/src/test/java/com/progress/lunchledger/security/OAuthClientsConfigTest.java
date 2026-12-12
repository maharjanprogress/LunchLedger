package com.progress.lunchledger.security;

import com.progress.lunchledger.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.client.registration.ClientRegistration;

import static org.assertj.core.api.Assertions.assertThat;

/** Google sign-in must never ask for Gmail: that is a separate, opt-in authorization. */
class OAuthClientsConfigTest {

    @Test
    void googleSignInAsksOnlyForProfileAndEmail() {
        OAuthClientsConfig config = new OAuthClientsConfig(new AppProperties(null, null, null, null, null,
                new AppProperties.OAuth(new AppProperties.Client("id", "secret"), null), null, null, null, null));

        ClientRegistration google = config.repository().orElseThrow().findByRegistrationId("google");

        assertThat(google.getScopes()).containsExactlyInAnyOrder("profile", "email");
        assertThat(google.getRedirectUri()).isEqualTo("{baseUrl}/{action}/oauth2/code/{registrationId}");
    }
}
