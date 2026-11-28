package com.progress.lunchledger.user;

/** Public view of a user, safe to show to other users. */
public record UserSummary(Long id, String username, String fullName, String avatarUrl) {

    public static UserSummary of(User u) {
        return u == null ? null : new UserSummary(u.getId(), u.getUsername(), u.getFullName(), u.getAvatarUrl());
    }
}
