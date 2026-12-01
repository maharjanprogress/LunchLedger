package com.progress.lunchledger.friend;

import com.progress.lunchledger.colleague.Colleague;
import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.friend.FriendDtos.FriendRequestResponse;
import com.progress.lunchledger.friend.FriendDtos.FriendRequests;
import com.progress.lunchledger.friend.FriendDtos.FriendResponse;
import com.progress.lunchledger.friend.FriendDtos.LinkedColleague;
import com.progress.lunchledger.friend.FriendDtos.Relation;
import com.progress.lunchledger.friend.FriendDtos.UserSearchResult;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import com.progress.lunchledger.user.UserSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FriendService {

    private final FriendshipRepository friendships;
    private final UserRepository users;
    private final ColleagueRepository colleagues;
    private final FriendEmails emails;

    @Transactional(readOnly = true)
    public List<UserSearchResult> search(Long me, String rawQuery) {
        String q = rawQuery == null ? "" : rawQuery.trim();
        if (q.length() < 2) {
            return List.of();
        }
        List<User> found = users.search(q, me, PageRequest.of(0, 20));
        if (found.isEmpty()) {
            return List.of();
        }
        Map<Long, Friendship> rel = friendships.findBetweenMany(me, found.stream().map(User::getId).toList()).stream()
                .collect(Collectors.toMap(f -> f.other(me).getId(), Function.identity()));
        return found.stream().map(u -> {
            Friendship f = rel.get(u.getId());
            Relation r = f == null ? Relation.NONE
                    : f.getStatus() == FriendshipStatus.ACCEPTED ? Relation.FRIENDS
                    : f.getRequester().getId().equals(me) ? Relation.REQUEST_SENT : Relation.REQUEST_RECEIVED;
            return new UserSearchResult(UserSummary.of(u), r, f == null || r == Relation.FRIENDS ? null : f.getId());
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<FriendResponse> friends(Long me) {
        List<Friendship> list = friendships.findForUser(me, FriendshipStatus.ACCEPTED);
        Map<Long, Colleague> myLinks = colleagues.findAllByOwner(me).stream()
                .filter(c -> c.getLinkedUser() != null)
                .collect(Collectors.toMap(c -> c.getLinkedUser().getId(), Function.identity()));
        Set<Long> tagsMe = colleagues.findLinkedTo(me).stream().map(c -> c.getOwner().getId()).collect(Collectors.toSet());
        return list.stream().map(f -> {
            User other = f.other(me);
            Colleague mine = myLinks.get(other.getId());
            return new FriendResponse(UserSummary.of(other), f.getRespondedAt(),
                    mine == null ? null : new LinkedColleague(mine.getId(), mine.getName()),
                    tagsMe.contains(other.getId()));
        }).sorted(Comparator.comparing(fr -> fr.user().fullName().toLowerCase())).toList();
    }

    @Transactional(readOnly = true)
    public FriendRequests requests(Long me) {
        List<Friendship> pending = friendships.findForUser(me, FriendshipStatus.PENDING);
        return new FriendRequests(
                pending.stream().filter(f -> f.getAddressee().getId().equals(me))
                        .map(f -> new FriendRequestResponse(f.getId(), UserSummary.of(f.getRequester()), f.getCreatedAt())).toList(),
                pending.stream().filter(f -> f.getRequester().getId().equals(me))
                        .map(f -> new FriendRequestResponse(f.getId(), UserSummary.of(f.getAddressee()), f.getCreatedAt())).toList());
    }

    /** Sending a request to someone who already asked you simply accepts theirs. */
    @Transactional
    public void send(Long me, Long targetId) {
        if (me.equals(targetId)) {
            throw ApiException.badRequest("You can't send a friend request to yourself");
        }
        User target = users.findById(targetId).orElseThrow(() -> ApiException.notFound("User"));
        var existing = friendships.findBetween(me, targetId);
        if (existing.isPresent()) {
            Friendship f = existing.get();
            if (f.getStatus() == FriendshipStatus.ACCEPTED) {
                throw ApiException.conflict("You're already friends");
            }
            if (f.getRequester().getId().equals(me)) {
                throw ApiException.conflict("Request already sent");
            }
            accept(f);
            return;
        }
        User requester = users.getReferenceById(me);
        Friendship f = new Friendship();
        f.setRequester(requester);
        f.setAddressee(target);
        f.setStatus(FriendshipStatus.PENDING);
        friendships.save(f);
        emails.requestReceived(requester, target);
    }

    @Transactional
    public void accept(Long me, Long requestId) {
        Friendship f = friendships.findById(requestId)
                .filter(x -> x.getStatus() == FriendshipStatus.PENDING && x.getAddressee().getId().equals(me))
                .orElseThrow(() -> ApiException.notFound("Friend request"));
        accept(f);
    }

    /** Declines an incoming request or cancels an outgoing one. */
    @Transactional
    public void removeRequest(Long me, Long requestId) {
        Friendship f = friendships.findById(requestId)
                .filter(x -> x.getStatus() == FriendshipStatus.PENDING
                        && (x.getAddressee().getId().equals(me) || x.getRequester().getId().equals(me)))
                .orElseThrow(() -> ApiException.notFound("Friend request"));
        friendships.delete(f);
    }

    /** Unfriending removes colleague tags both ways; lunch and payment history stay. */
    @Transactional
    public void unfriend(Long me, Long otherId) {
        Friendship f = friendships.findBetween(me, otherId)
                .filter(x -> x.getStatus() == FriendshipStatus.ACCEPTED)
                .orElseThrow(() -> ApiException.notFound("Friend"));
        colleagues.unlinkBetween(me, otherId);
        friendships.delete(f);
    }

    /** Emails the person who sent the request (also when it was accepted by sending one back). */
    private void accept(Friendship f) {
        f.setStatus(FriendshipStatus.ACCEPTED);
        f.setRespondedAt(Instant.now());
        emails.requestAccepted(f.getRequester(), f.getAddressee());
    }
}
