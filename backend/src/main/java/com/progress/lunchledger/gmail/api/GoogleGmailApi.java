package com.progress.lunchledger.gmail.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.gmail.parse.MessageHeader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Talks to Google's OAuth and Gmail REST endpoints directly (no Google client library). Uses the same
 * OAuth client id/secret as Google sign-in, but a separate redirect URI and only the Gmail read-only scope.
 */
@Slf4j
@Component
public class GoogleGmailApi implements GmailApi {

    static final String AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    static final String REVOKE_URL = "https://oauth2.googleapis.com/revoke";
    static final String GMAIL_URL = "https://gmail.googleapis.com/gmail/v1/users/me";

    private static final Pattern MESSAGE_ID = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");
    private static final Set<String> AUTH_REASONS = Set.of(
            "insufficientPermissions", "ACCESS_TOKEN_SCOPE_INSUFFICIENT", "authError", "invalid_grant", "unauthorized_client");

    private final RestClient http;
    private final ObjectMapper json;
    private final AppProperties props;

    public GoogleGmailApi(RestClient.Builder builder, ObjectMapper json, AppProperties props) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
        factory.setReadTimeout(Duration.ofSeconds(30));
        this.http = builder.requestFactory(factory).build();
        this.json = json;
        this.props = props;
    }

    @Override
    public String authorizationUrl(String redirectUri, String state, String codeChallenge) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("client_id", client().clientId());
        q.put("redirect_uri", redirectUri);
        q.put("response_type", "code");
        q.put("scope", SCOPE);
        q.put("access_type", "offline");
        // Always show consent (so Google returns a refresh token) and let the user pick which account.
        q.put("prompt", "consent select_account");
        q.put("state", state);
        q.put("code_challenge", codeChallenge);
        q.put("code_challenge_method", "S256");
        return AUTH_URL + "?" + form(q);
    }

    @Override
    public TokenGrant exchangeCode(String code, String codeVerifier, String redirectUri) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("code", code);
        f.put("client_id", client().clientId());
        f.put("client_secret", client().clientSecret());
        f.put("redirect_uri", redirectUri);
        f.put("grant_type", "authorization_code");
        f.put("code_verifier", codeVerifier);
        JsonNode r = postForm(TOKEN_URL, f);
        Set<String> scopes = Arrays.stream(r.path("scope").asText("").split("\\s+"))
                .filter(s -> !s.isBlank()).collect(Collectors.toCollection(LinkedHashSet::new));
        return new TokenGrant(text(r, "access_token"), r.path("refresh_token").asText(null), scopes);
    }

    @Override
    public String accessToken(String refreshToken) {
        Map<String, String> f = new LinkedHashMap<>();
        f.put("refresh_token", refreshToken);
        f.put("client_id", client().clientId());
        f.put("client_secret", client().clientSecret());
        f.put("grant_type", "refresh_token");
        return text(postForm(TOKEN_URL, f), "access_token");
    }

    @Override
    public void revoke(String token) {
        try {
            postForm(REVOKE_URL, Map.of("token", token));
        } catch (RuntimeException e) {
            log.info("Revoking a Gmail token failed (ignored): {}", e.getMessage());
        }
    }

    @Override
    public String profileEmail(String accessToken) {
        return text(get(accessToken, URI.create(GMAIL_URL + "/profile"), false), "emailAddress");
    }

    @Override
    public List<String> listMessageIds(String accessToken, String query, int limit) {
        List<String> ids = new ArrayList<>();
        String pageToken = null;
        do {
            String url = GMAIL_URL + "/messages?maxResults=" + Math.min(100, limit) + "&q=" + enc(query)
                    + (pageToken == null ? "" : "&pageToken=" + enc(pageToken));
            JsonNode r = get(accessToken, URI.create(url), false);
            for (JsonNode m : r.path("messages")) {
                String id = m.path("id").asText("");
                if (MESSAGE_ID.matcher(id).matches()) {
                    ids.add(id);
                }
            }
            pageToken = r.path("nextPageToken").asText(null);
        } while (pageToken != null && ids.size() < limit);
        return ids.size() > limit ? ids.subList(0, limit) : ids;
    }

    @Override
    public Optional<FetchedMessage> getMessage(String accessToken, String id) {
        if (!MESSAGE_ID.matcher(id).matches()) {
            return Optional.empty();
        }
        JsonNode r = get(accessToken, URI.create(GMAIL_URL + "/messages/" + id + "?format=full"), true);
        if (r.isMissingNode()) {
            return Optional.empty();
        }
        JsonNode payload = r.path("payload");
        List<MessageHeader> headers = new ArrayList<>();
        for (JsonNode h : payload.path("headers")) {
            headers.add(new MessageHeader(h.path("name").asText(""), h.path("value").asText("")));
        }
        long internal = r.path("internalDate").asLong(0);
        if (internal <= 0) {
            throw new IllegalStateException("Message " + id + " has no internal date");
        }
        return Optional.of(new FetchedMessage(id, Instant.ofEpochMilli(internal), headers, MimeText.extract(payload)));
    }

    // ---------------------------------------------------------------------------------------------

    private AppProperties.Client client() {
        AppProperties.Client google = props.oauth() == null ? null : props.oauth().google();
        if (google == null || !google.isConfigured()) {
            throw new IllegalStateException("Google OAuth client is not configured");
        }
        return google;
    }

    private JsonNode postForm(String url, Map<String, String> form) {
        try {
            return http.post().uri(URI.create(url))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form(form))
                    .exchange((req, res) -> handle(res.getStatusCode().value(), read(res.getBody().readAllBytes()), false));
        } catch (RestClientException e) {
            throw unwrap(e);
        }
    }

    private JsonNode get(String accessToken, URI uri, boolean notFoundIsEmpty) {
        try {
            return http.get().uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .exchange((req, res) -> handle(res.getStatusCode().value(), read(res.getBody().readAllBytes()), notFoundIsEmpty));
        } catch (RestClientException e) {
            throw unwrap(e);
        }
    }

    private JsonNode handle(int status, JsonNode body, boolean notFoundIsEmpty) {
        if (status >= 200 && status < 300) {
            return body;
        }
        if (status == 404 && notFoundIsEmpty) {
            return MissingNode.getInstance();
        }
        String reason = reason(body);
        String message = "Google answered " + status + (reason.isEmpty() ? "" : " (" + reason + ")");
        if (status == 401 || AUTH_REASONS.contains(reason) || (status == 400 && "invalid_grant".equals(reason))) {
            throw new GmailAuthException(message);
        }
        throw new GmailApiException(message);
    }

    /** OAuth errors: {"error":"invalid_grant"}. API errors: {"error":{"errors":[{"reason":...}],"status":...}}. */
    static String reason(JsonNode body) {
        JsonNode error = body.path("error");
        if (error.isTextual()) {
            return error.asText();
        }
        String r = error.path("errors").path(0).path("reason").asText("");
        if (r.isEmpty()) {
            r = error.path("details").path(0).path("reason").asText("");
        }
        return r.isEmpty() ? error.path("status").asText("") : r;
    }

    private JsonNode read(byte[] body) {
        if (body == null || body.length == 0) {
            return json.createObjectNode();
        }
        try {
            return json.readTree(body);
        } catch (IOException e) {
            return json.createObjectNode();
        }
    }

    private static RuntimeException unwrap(RestClientException e) {
        Throwable c = e.getCause();
        if (c instanceof GmailAuthException a) {
            return a;
        }
        if (c instanceof GmailApiException g) {
            return g;
        }
        return new GmailApiException("Couldn't reach Google: " + e.getMessage(), e);
    }

    private static String text(JsonNode node, String field) {
        String v = node.path(field).asText(null);
        if (v == null || v.isBlank()) {
            throw new GmailApiException("Google's answer has no " + field);
        }
        return v;
    }

    private static String form(Map<String, String> values) {
        return values.entrySet().stream().map(e -> enc(e.getKey()) + "=" + enc(e.getValue())).collect(Collectors.joining("&"));
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
