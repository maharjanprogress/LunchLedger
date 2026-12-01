package com.progress.lunchledger.friend;

import com.progress.lunchledger.colleague.ColleagueRepository;
import com.progress.lunchledger.common.ApiException;
import com.progress.lunchledger.user.User;
import com.progress.lunchledger.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Which friend-request email goes to whom. */
@ExtendWith(MockitoExtension.class)
class FriendServiceEmailTest {

    @Mock
    private FriendshipRepository friendships;
    @Mock
    private UserRepository users;
    @Mock
    private ColleagueRepository colleagues;
    @Mock
    private FriendEmails emails;
    @InjectMocks
    private FriendService service;

    private final User me = user(1);
    private final User other = user(2);

    private static User user(long id) {
        User u = new User();
        u.setId(id);
        u.setUsername("user" + id);
        u.setFullName("User " + id);
        u.setEmail("user" + id + "@gmail.com");
        return u;
    }

    private static Friendship pending(User requester, User addressee) {
        Friendship f = new Friendship();
        f.setId(10L);
        f.setRequester(requester);
        f.setAddressee(addressee);
        f.setStatus(FriendshipStatus.PENDING);
        return f;
    }

    @Test
    void sendingARequestEmailsTheAddressee() {
        when(users.findById(2L)).thenReturn(Optional.of(other));
        when(friendships.findBetween(1L, 2L)).thenReturn(Optional.empty());
        when(users.getReferenceById(1L)).thenReturn(me);

        service.send(1L, 2L);

        verify(emails).requestReceived(me, other);
        verify(emails, never()).requestAccepted(any(), any());
    }

    @Test
    void sendingBackAPendingRequestAcceptsItAndEmailsTheOriginalRequester() {
        Friendship theirs = pending(other, me);
        when(users.findById(2L)).thenReturn(Optional.of(other));
        when(friendships.findBetween(1L, 2L)).thenReturn(Optional.of(theirs));

        service.send(1L, 2L);

        assertThat(theirs.getStatus()).isEqualTo(FriendshipStatus.ACCEPTED);
        verify(emails).requestAccepted(other, me);
        verify(emails, never()).requestReceived(any(), any());
    }

    @Test
    void acceptingEmailsTheRequester() {
        when(friendships.findById(10L)).thenReturn(Optional.of(pending(other, me)));

        service.accept(1L, 10L);

        verify(emails).requestAccepted(other, me);
    }

    @Test
    void aRepeatedRequestSendsNothing() {
        when(users.findById(2L)).thenReturn(Optional.of(other));
        when(friendships.findBetween(1L, 2L)).thenReturn(Optional.of(pending(me, other)));

        assertThatThrownBy(() -> service.send(1L, 2L)).isInstanceOf(ApiException.class);

        verifyNoInteractions(emails);
    }

    @Test
    void decliningOrCancellingSendsNothing() {
        when(friendships.findById(10L)).thenReturn(Optional.of(pending(other, me)));

        service.removeRequest(1L, 10L);

        verifyNoInteractions(emails);
    }
}
