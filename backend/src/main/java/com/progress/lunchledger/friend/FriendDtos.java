package com.progress.lunchledger.friend;

import com.progress.lunchledger.user.UserSummary;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;

public final class FriendDtos {

    private FriendDtos() {
    }

    public enum Relation {NONE, FRIENDS, REQUEST_SENT, REQUEST_RECEIVED}

    public record UserSearchResult(UserSummary user, Relation relation, Long requestId) {
    }

    public record SendRequest(@NotNull(message = "Pick a user") Long userId) {
    }

    public record FriendRequestResponse(Long id, UserSummary user, Instant createdAt) {
    }

    public record FriendRequests(List<FriendRequestResponse> incoming, List<FriendRequestResponse> outgoing) {
    }

    /**
     * @param myColleague the entry in my colleague list tagged to this friend (if any)
     * @param tagsMe      whether this friend has tagged one of their entries to me (so I can see that tab)
     */
    public record FriendResponse(UserSummary user, Instant friendsSince, LinkedColleague myColleague, boolean tagsMe) {
    }

    public record LinkedColleague(Long id, String name) {
    }
}
