package com.progress.lunchledger.auth;

import com.progress.lunchledger.auth.AuthDtos.ChangePasswordRequest;
import com.progress.lunchledger.auth.AuthDtos.LoginRequest;
import com.progress.lunchledger.auth.AuthDtos.MeResponse;
import com.progress.lunchledger.auth.AuthDtos.RegisterRequest;
import com.progress.lunchledger.auth.AuthDtos.UpdateProfileRequest;
import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.security.OAuthClientsConfig;
import com.progress.lunchledger.user.Role;
import com.progress.lunchledger.user.RoleRepository;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserIdentity;
import com.progress.lunchledger.user.UserIdentityRepository;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final UserIdentityRepository identities;
    private final ColleagueRepository colleagues;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User register(RegisterRequest req) {
        String username = req.username().trim();
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsernameIgnoreCase(username)) {
            throw ApiException.conflict("That username is taken");
        }
        if (users.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with that email already exists");
        }
        return createUser(username, email, req.fullName().trim(), passwordEncoder.encode(req.password()), null);
    }

    @Transactional(readOnly = true)
    public User authenticate(LoginRequest req) {
        String id = req.identifier().trim();
        Optional<User> user = id.contains("@") ? users.findByEmailIgnoreCase(id) : users.findByUsernameIgnoreCase(id);
        User u = user.orElseThrow(() -> new BadCredentialsException("bad credentials"));
        if (u.getPasswordHash() == null) {
            throw ApiException.badRequest("This account uses Google or GitHub sign-in. Use that button, or set a password from your profile.");
        }
        if (!passwordEncoder.matches(req.password(), u.getPasswordHash())) {
            throw new BadCredentialsException("bad credentials");
        }
        return u;
    }

    /**
     * Find the user behind an OAuth login, linking by verified email to an existing account,
     * or create a new one with a generated username.
     */
    @Transactional
    public User findOrCreateOAuthUser(String provider, Map<String, Object> attrs) {
        String providerUserId = String.valueOf(attrs.get(OAuthClientsConfig.GOOGLE.equals(provider) ? "sub" : "id"));
        Optional<UserIdentity> existing = identities.findByProviderAndProviderUserId(provider, providerUserId);
        if (existing.isPresent()) {
            return existing.get().getUser();
        }

        String email = (String) attrs.get("email");
        if (email == null || email.isBlank()) {
            throw ApiException.badRequest("Your " + provider + " account has no verified email we can use.");
        }
        email = email.trim().toLowerCase(Locale.ROOT);
        String avatar = (String) attrs.get(OAuthClientsConfig.GOOGLE.equals(provider) ? "picture" : "avatar_url");

        User user = users.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            String login = OAuthClientsConfig.GITHUB.equals(provider) ? (String) attrs.get("login") : null;
            String base = login != null ? login : email.substring(0, email.indexOf('@'));
            String name = (String) attrs.get("name");
            user = createUser(uniqueUsername(base), email, name == null || name.isBlank() ? base : name, null, avatar);
        } else if (user.getAvatarUrl() == null && avatar != null) {
            user.setAvatarUrl(avatar);
        }
        identities.save(new UserIdentity(user, provider, providerUserId));
        return user;
    }

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
        return toMe(get(userId));
    }

    @Transactional
    public MeResponse updateProfile(Long userId, UpdateProfileRequest req) {
        User u = get(userId);
        String username = req.username().trim();
        if (!username.equalsIgnoreCase(u.getUsername()) && users.existsByUsernameIgnoreCase(username)) {
            throw ApiException.conflict("That username is taken");
        }
        u.setUsername(username);
        u.setFullName(req.fullName().trim());
        return toMe(u);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User u = get(userId);
        if (u.getPasswordHash() != null
                && (req.currentPassword() == null || !passwordEncoder.matches(req.currentPassword(), u.getPasswordHash()))) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        u.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    @Transactional
    public User createUser(String username, String email, String fullName, String passwordHash, String avatarUrl) {
        Role client = roles.findByName(Role.CLIENT).orElseThrow(() -> new IllegalStateException("CLIENT role missing"));
        User u = new User();
        u.setUsername(username);
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPasswordHash(passwordHash);
        u.setAvatarUrl(avatarUrl);
        u.getRoles().add(client);
        users.save(u);
        colleagues.save(Colleague.selfFor(u));
        return u;
    }

    public MeResponse toMe(User u) {
        return new MeResponse(u.getId(), u.getUsername(), u.getEmail(), u.getFullName(), u.getAvatarUrl(),
                u.getRoles().stream().map(Role::getName).sorted().toList(),
                u.getPasswordHash() != null,
                identities.findProvidersByUserId(u.getId()));
    }

    private User get(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    private String uniqueUsername(String raw) {
        String base = raw.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "");
        if (base.length() < 3) {
            base = (base + "user").substring(0, Math.max(3, base.length()));
        }
        if (base.length() > 34) {
            base = base.substring(0, 34);
        }
        String candidate = base;
        int n = 1;
        while (users.existsByUsernameIgnoreCase(candidate)) {
            candidate = base + (++n);
        }
        return candidate;
    }
}
