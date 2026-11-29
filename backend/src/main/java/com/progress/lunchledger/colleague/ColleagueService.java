package com.progress.lunchledger.colleague;

import com.progress.lunchledger.colleague.ColleagueDtos.ColleagueLedger;
import com.progress.lunchledger.colleague.ColleagueDtos.ColleagueRequest;
import com.progress.lunchledger.colleague.ColleagueDtos.ColleagueResponse;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.friend.FriendshipRepository;
import com.progress.lunchledger.ledger.LedgerDtos.Ledger;
import com.progress.lunchledger.ledger.LedgerDtos.Totals;
import com.progress.lunchledger.ledger.LedgerService;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ColleagueService {

    private final ColleagueRepository colleagues;
    private final UserRepository users;
    private final FriendshipRepository friendships;
    private final LedgerService ledger;

    @Transactional(readOnly = true)
    public List<ColleagueResponse> list(Long ownerId, boolean includeArchived) {
        List<Colleague> list = colleagues.findAllByOwner(ownerId).stream()
                .filter(c -> includeArchived || !c.isArchived())
                .toList();
        Map<Long, Totals> totals = ledger.totalsFor(list);
        return list.stream().map(c -> ColleagueResponse.of(c, totals.get(c.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public ColleagueLedger get(Long ownerId, Long id) {
        Colleague c = owned(ownerId, id);
        Ledger l = ledger.ledger(c);
        return new ColleagueLedger(ColleagueResponse.of(c, l.totals()), l);
    }

    @Transactional
    public ColleagueResponse create(Long ownerId, ColleagueRequest req) {
        Colleague c = new Colleague();
        c.setOwner(users.getReferenceById(ownerId));
        apply(c, req);
        colleagues.save(c);
        return ColleagueResponse.of(c, ledger.totalsFor(c));
    }

    @Transactional
    public ColleagueResponse update(Long ownerId, Long id, ColleagueRequest req) {
        Colleague c = owned(ownerId, id);
        if (c.isSelf()) {
            // "Me" can't be renamed; only notes are editable.
            c.setNotes(blankToNull(req.notes()));
        } else {
            apply(c, req);
        }
        return ColleagueResponse.of(c, ledger.totalsFor(c));
    }

    /** "Remove" archives: hidden from new lunches, but history and balance stay. */
    @Transactional
    public ColleagueResponse archive(Long ownerId, Long id) {
        Colleague c = owned(ownerId, id);
        if (c.isSelf()) {
            throw ApiException.badRequest("You can't remove yourself");
        }
        c.setArchived(true);
        c.setRegular(false);
        return ColleagueResponse.of(c, ledger.totalsFor(c));
    }

    @Transactional
    public ColleagueResponse restore(Long ownerId, Long id) {
        Colleague c = owned(ownerId, id);
        c.setArchived(false);
        return ColleagueResponse.of(c, ledger.totalsFor(c));
    }

    /** Tag a colleague entry to an accepted friend so they can see what they owe. */
    @Transactional
    public ColleagueResponse link(Long ownerId, Long id, Long friendUserId) {
        Colleague c = owned(ownerId, id);
        if (c.isSelf()) {
            throw ApiException.badRequest("\"Me\" can't be linked to another account");
        }
        if (!friendships.areFriends(ownerId, friendUserId)) {
            throw ApiException.badRequest("You can only link colleagues to accepted friends");
        }
        colleagues.findByOwnerAndLinkedUser(ownerId, friendUserId)
                .filter(other -> !other.getId().equals(c.getId()))
                .ifPresent(other -> {
                    throw ApiException.conflict("That friend is already linked to " + other.getName());
                });
        User friend = users.findById(friendUserId).orElseThrow(() -> ApiException.notFound("User"));
        c.setLinkedUser(friend);
        return ColleagueResponse.of(c, ledger.totalsFor(c));
    }

    @Transactional
    public ColleagueResponse unlink(Long ownerId, Long id) {
        Colleague c = owned(ownerId, id);
        c.setLinkedUser(null);
        return ColleagueResponse.of(c, ledger.totalsFor(c));
    }

    private Colleague owned(Long ownerId, Long id) {
        return colleagues.findOwned(id, ownerId).orElseThrow(() -> ApiException.notFound("Colleague"));
    }

    private static void apply(Colleague c, ColleagueRequest req) {
        c.setName(req.name().trim());
        c.setNotes(blankToNull(req.notes()));
        if (req.regular() != null) {
            c.setRegular(req.regular());
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
