package com.progress.lunchledger.gmail.api;

import java.util.Set;

/** Result of exchanging an authorization code. {@code scopes} are the ones the user actually granted. */
public record TokenGrant(String accessToken, String refreshToken, Set<String> scopes) {
}
