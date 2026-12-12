package com.progress.lunchledger.security;

import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.user.Role;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Tokens stop working once the user's token version moves on (password changed or reset). */
class JwtAuthFilterTest {

    private final JwtService jwt = new JwtService(new AppProperties(null, null, null,
            new AppProperties.Jwt("test-secret", 72), null, null, null, null, null, null));
    private final UserRepository users = mock(UserRepository.class);
    private final JwtAuthFilter filter = new JwtAuthFilter(jwt, users);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static User user(int tokenVersion) {
        User u = new User();
        u.setId(5L);
        u.setUsername("asha");
        Role client = mock(Role.class);
        when(client.getName()).thenReturn(Role.CLIENT);
        u.getRoles().add(client);
        u.setTokenVersion(tokenVersion);
        return u;
    }

    private boolean authenticates(String token) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/auth/me");
        req.addHeader("Authorization", "Bearer " + token);
        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());
        return SecurityContextHolder.getContext().getAuthentication() != null;
    }

    @Test
    void aCurrentTokenWorks() throws Exception {
        String token = jwt.issue(user(2));
        when(users.findTokenVersion(5L)).thenReturn(Optional.of(2));

        assertThat(authenticates(token)).isTrue();
    }

    @Test
    void aTokenFromBeforeThePasswordChangeIsRefused() throws Exception {
        String token = jwt.issue(user(2));
        when(users.findTokenVersion(5L)).thenReturn(Optional.of(3));

        assertThat(authenticates(token)).isFalse();
    }

    @Test
    void aDeletedUsersTokenIsRefused() throws Exception {
        String token = jwt.issue(user(0));
        when(users.findTokenVersion(5L)).thenReturn(Optional.empty());

        assertThat(authenticates(token)).isFalse();
    }

    @Test
    void revokingBumpsTheVersion() {
        User u = user(0);
        u.revokeTokens();
        assertThat(u.getTokenVersion()).isEqualTo(1);
    }
}
