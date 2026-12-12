package com.progress.lunchledger.gmail.api;

import java.util.List;
import java.util.Optional;

/** The few Google OAuth and Gmail calls payment tracking needs. Read-only on the mailbox. */
public interface GmailApi {

    String SCOPE = "https://www.googleapis.com/auth/gmail.readonly";

    /** Builds the consent URL (offline access, PKCE, only the Gmail read-only scope). */
    String authorizationUrl(String redirectUri, String state, String codeChallenge);

    TokenGrant exchangeCode(String code, String codeVerifier, String redirectUri);

    /** @throws GmailAuthException if Google no longer accepts the refresh token */
    String accessToken(String refreshToken);

    /** Best effort; failures are ignored. */
    void revoke(String token);

    String profileEmail(String accessToken);

    /** Message ids matching a Gmail search, newest first, at most {@code limit}. */
    List<String> listMessageIds(String accessToken, String query, int limit);

    /** Empty if the message no longer exists. */
    Optional<FetchedMessage> getMessage(String accessToken, String id);
}
