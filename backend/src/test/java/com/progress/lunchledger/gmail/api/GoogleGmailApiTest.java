package com.progress.lunchledger.gmail.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.progress.lunchledger.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GoogleGmailApiTest {

    private final GoogleGmailApi api = new GoogleGmailApi(RestClient.builder(), new ObjectMapper(),
            new AppProperties(null, null, null, null, null,
                    new AppProperties.OAuth(new AppProperties.Client("client-id.apps.googleusercontent.com", "secret"), null),
                    null, null, null, null));

    @Test
    void consentUrlAsksOnlyForGmailReadOnlyWithOfflineAccessAndPkce() {
        String url = api.authorizationUrl("https://lunch.example.com/api/gmail/oauth/callback", "st", "ch");
        Map<String, String> q = UriComponentsBuilder.fromUriString(url).build().getQueryParams().toSingleValueMap();

        assertThat(url).startsWith("https://accounts.google.com/o/oauth2/v2/auth?");
        assertThat(decode(q.get("scope"))).isEqualTo("https://www.googleapis.com/auth/gmail.readonly");
        assertThat(q.get("access_type")).isEqualTo("offline");
        assertThat(q.get("code_challenge_method")).isEqualTo("S256");
        assertThat(q.get("code_challenge")).isEqualTo("ch");
        assertThat(q.get("state")).isEqualTo("st");
        assertThat(decode(q.get("redirect_uri"))).isEqualTo("https://lunch.example.com/api/gmail/oauth/callback");
        assertThat(q).doesNotContainKey("include_granted_scopes");
    }

    @Test
    void readsErrorReasons() throws Exception {
        ObjectMapper json = new ObjectMapper();
        assertThat(GoogleGmailApi.reason(json.readTree("{\"error\":\"invalid_grant\"}"))).isEqualTo("invalid_grant");
        assertThat(GoogleGmailApi.reason(json.readTree(
                "{\"error\":{\"code\":403,\"errors\":[{\"reason\":\"insufficientPermissions\"}],\"status\":\"PERMISSION_DENIED\"}}")))
                .isEqualTo("insufficientPermissions");
        assertThat(GoogleGmailApi.reason(json.readTree("{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\"}}")))
                .isEqualTo("RESOURCE_EXHAUSTED");
    }

    private static String decode(String s) {
        return java.net.URLDecoder.decode(s, java.nio.charset.StandardCharsets.UTF_8);
    }
}
