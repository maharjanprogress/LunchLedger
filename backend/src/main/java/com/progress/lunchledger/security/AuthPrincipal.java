package com.progress.lunchledger.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

/**
 * The authenticated caller, reconstructed from the JWT on each request.
 *
 * @param tokenVersion the user's token version when the token was issued; tokens from before a password
 *                     change carry an older one and are refused
 */
public record AuthPrincipal(Long id, String username, List<String> roles, int tokenVersion) {

    public List<GrantedAuthority> authorities() {
        return roles.stream().<GrantedAuthority>map(r -> new SimpleGrantedAuthority("ROLE_" + r)).toList();
    }
}
