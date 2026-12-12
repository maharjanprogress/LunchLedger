package com.progress.lunchledger.gmail;

import com.progress.lunchledger.gmail.api.GmailApi;
import com.progress.lunchledger.gmail.api.TokenGrant;
import com.progress.lunchledger.support.PostgresIntegrationTest;
import com.progress.lunchledger.user.User;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The separate Gmail authorization, end to end through the HTTP layer (Google mocked). */
class GmailOAuthFlowIntegrationTest extends PostgresIntegrationTest {

    private static final String REDIRECT = "https://lunch.example.test/api/gmail/oauth/callback";
    private static final String REFRESH = "1//refresh-token-from-google";

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void google() {
        when(gmailApi.authorizationUrl(anyString(), anyString(), anyString()))
                .thenAnswer(inv -> "https://accounts.google.com/o/oauth2/v2/auth?state=" + inv.getArgument(1));
    }

    private record Started(String state, Cookie cookie, String challenge) {
    }

    private Started start(User u) throws Exception {
        MockHttpServletResponse res = mvc.perform(post("/api/gmail/connect").header(HttpHeaders.AUTHORIZATION, bearer(u)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorizationUrl").exists())
                .andReturn().getResponse();
        String setCookie = res.getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains("ll_gmail_oauth=").contains("HttpOnly").contains("Secure")
                .contains("SameSite=Lax").contains("Path=/api/gmail/oauth/callback");
        String nonce = setCookie.substring("ll_gmail_oauth=".length(), setCookie.indexOf(';'));
        ArgumentCaptor<String> state = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> challenge = ArgumentCaptor.forClass(String.class);
        verify(gmailApi, org.mockito.Mockito.atLeastOnce()).authorizationUrl(eq(REDIRECT), state.capture(), challenge.capture());
        return new Started(state.getValue(), new Cookie("ll_gmail_oauth", nonce), challenge.getValue());
    }

    private String callback(Started s, Cookie cookie) throws Exception {
        var req = get("/api/gmail/oauth/callback").param("code", "auth-code").param("state", s.state());
        if (cookie != null) {
            req = req.cookie(cookie);
        }
        return mvc.perform(req).andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
    }

    private static String errorOf(String redirect) {
        String raw = UriComponentsBuilder.fromUriString(redirect).build().getQueryParams().getFirst("gmailError");
        return raw == null ? null : URLDecoder.decode(raw, StandardCharsets.UTF_8);
    }

    @Test
    void connectsWithStateCookieAndPkceThenStartsMonitoringOnceASenderIsSaved() throws Exception {
        User owner = user("owner");
        Started s = start(owner);
        ArgumentCaptor<String> verifier = ArgumentCaptor.forClass(String.class);
        when(gmailApi.exchangeCode(eq("auth-code"), verifier.capture(), eq(REDIRECT)))
                .thenReturn(new TokenGrant("access", REFRESH, Set.of(GmailApi.SCOPE)));
        when(gmailApi.profileEmail("access")).thenReturn("Alerts.Inbox@Gmail.com");

        String redirect = callback(s, s.cookie());

        assertThat(redirect).isEqualTo("https://lunch.example.test/settings/payments?gmail=connected");
        assertThat(GmailOAuthService.challenge(verifier.getValue())).isEqualTo(s.challenge());
        GmailConnection c = connections.findByUserId(owner.getId()).orElseThrow();
        assertThat(c.getStatus()).isEqualTo(GmailStatus.ACTIVE);
        assertThat(c.getGmailAddress()).isEqualTo("alerts.inbox@gmail.com");
        assertThat(c.getRefreshTokenEnc()).doesNotContain(REFRESH);
        assertThat(cipher.decrypt(c.getRefreshTokenEnc(), owner.getId())).isEqualTo(REFRESH);
        assertThat(c.getMonitoringSince()).isNull(); // no sender yet: nothing is read
        assertThat(c.getKeywords()).containsExactly("lunchledger");

        mvc.perform(put("/api/gmail/settings").header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"keywords":["lunch","LunchLedger"],"intervalMinutes":30,
                                 "senders":[{"address":"Txn@Bank.example.np","method":"BANK_TRANSFER","includesRemarks":true}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monitoring").value(true))
                .andExpect(jsonPath("$.monitoringSince").exists())
                .andExpect(jsonPath("$.intervalMinutes").value(30))
                .andExpect(jsonPath("$.senders[0].address").value("txn@bank.example.np"))
                .andExpect(jsonPath("$.keywords.length()").value(2));

        // The state works once.
        assertThat(errorOf(callback(s, s.cookie()))).contains("expired or was already used");
    }

    @Test
    void refusesACallbackFromAnotherBrowser() throws Exception {
        User owner = user("owner");
        Started s = start(owner);

        assertThat(errorOf(callback(s, null))).contains("same browser");
        verify(gmailApi, never()).exchangeCode(anyString(), anyString(), anyString());
        assertThat(connections.findByUserId(owner.getId())).isEmpty();
    }

    @Test
    void refusesACallbackWithSomeoneElsesCookie() throws Exception {
        Started victim = start(user("victim"));
        Started attacker = start(user("attacker"));

        assertThat(errorOf(callback(victim, attacker.cookie()))).contains("same browser");
        verify(gmailApi, never()).exchangeCode(anyString(), anyString(), anyString());
    }

    @Test
    void refusesWhenTheGmailBoxWasUnticked() throws Exception {
        User owner = user("owner");
        Started s = start(owner);
        when(gmailApi.exchangeCode(anyString(), anyString(), anyString()))
                .thenReturn(new TokenGrant("access", REFRESH, Set.of("openid")));

        assertThat(errorOf(callback(s, s.cookie()))).contains("permission to read your email");
        verify(gmailApi).revoke(REFRESH);
        assertThat(connections.findByUserId(owner.getId())).isEmpty();
    }

    @Test
    void deniedConsentChangesNothing() throws Exception {
        User owner = user("owner");
        Started s = start(owner);

        String redirect = mvc.perform(get("/api/gmail/oauth/callback").param("error", "access_denied")
                        .param("state", s.state()).cookie(s.cookie()))
                .andReturn().getResponse().getRedirectedUrl();

        assertThat(errorOf(redirect)).contains("wasn't allowed");
        verify(gmailApi, never()).exchangeCode(anyString(), anyString(), anyString());
    }

    @Test
    void disconnectRevokesAtGoogleAndForgetsTheSetupTimeButKeepsSettings() throws Exception {
        User owner = user("owner");
        GmailConnection c = monitoredGmail(owner, true);

        mvc.perform(delete("/api/gmail/connection").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DISCONNECTED"))
                .andExpect(jsonPath("$.senders[0].address").value(BANK));

        verify(gmailApi).revoke("1//refresh-" + owner.getId());
        GmailConnection after = connections.findByUserId(owner.getId()).orElseThrow();
        assertThat(after.getRefreshTokenEnc()).isNull();
        assertThat(after.getMonitoringSince()).isNull();
        assertThat(after.getId()).isEqualTo(c.getId());
    }

    @Test
    void reconnectingAfterAnErrorCatchesUpFromTheOldSetupTime() throws Exception {
        User owner = user("owner");
        GmailConnection c = monitoredGmail(owner, true);
        jdbc.update("UPDATE gmail_connections SET status = 'NEEDS_RECONNECT', refresh_token_enc = NULL WHERE id = ?", c.getId());
        Started s = start(owner);
        when(gmailApi.exchangeCode(anyString(), anyString(), anyString()))
                .thenReturn(new TokenGrant("access", REFRESH, Set.of(GmailApi.SCOPE)));
        when(gmailApi.profileEmail("access")).thenReturn(c.getGmailAddress());

        callback(s, s.cookie());

        GmailConnection after = connections.findByUserId(owner.getId()).orElseThrow();
        assertThat(after.getStatus()).isEqualTo(GmailStatus.ACTIVE);
        assertThat(after.getMonitoringSince()).isEqualTo(c.getMonitoringSince());
        assertThat(after.getNextSyncAt()).isNotNull();
        verify(gmailApi, never()).revoke(anyString());
    }

    @Test
    void settingsAreValidated() throws Exception {
        User owner = user("owner");
        String auth = bearer(owner);

        mvc.perform(put("/api/gmail/settings").header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keywords\":[\"lunch\"],\"intervalMinutes\":15,\"senders\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Add at least one sender to watch"));
        mvc.perform(put("/api/gmail/settings").header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keywords\":[\"lunch\"],\"intervalMinutes\":10,\"senders\":[{\"address\":\"a@b.np\",\"method\":\"CASH\",\"includesRemarks\":true}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/gmail/settings").header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keywords\":[\"lu nch\"],\"intervalMinutes\":15,\"senders\":[{\"address\":\"a@b.np\",\"method\":\"CASH\",\"includesRemarks\":true}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/gmail/settings").header(HttpHeaders.AUTHORIZATION, auth).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keywords\":[\"lunch\"],\"intervalMinutes\":15,\"senders\":[{\"address\":\"not-an-email\",\"method\":\"CASH\",\"includesRemarks\":true}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyTheCallbackIsPublic() throws Exception {
        mvc.perform(get("/api/gmail")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/gmail/connect")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/gmail/sync")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/gmail/oauth/callback")).andExpect(status().is3xxRedirection());
        verify(gmailApi, never()).exchangeCode(any(), any(), any());
    }

    @Test
    void reportsAvailabilityAndDefaults() throws Exception {
        mvc.perform(get("/api/gmail").header(HttpHeaders.AUTHORIZATION, bearer(user("fresh"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.status").value("DISCONNECTED"))
                .andExpect(jsonPath("$.keywords[0]").value("lunchledger"))
                .andExpect(jsonPath("$.intervalOptions[0]").value(15))
                .andExpect(jsonPath("$.reviewCount").value(0));
    }
}
