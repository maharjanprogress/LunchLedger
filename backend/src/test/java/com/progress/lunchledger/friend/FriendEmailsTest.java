package com.progress.lunchledger.friend;

import com.progress.lunchledger.config.AppProperties;
import com.progress.lunchledger.notification.EmailMessage;
import com.progress.lunchledger.notification.EmailPublisher;
import com.progress.lunchledger.user.User;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class FriendEmailsTest {

    private final EmailPublisher publisher = mock(EmailPublisher.class);
    private final FriendEmails emails = new FriendEmails(publisher, new AppProperties("Asia/Kathmandu",
            "https://lunch.progress.com.np/", null, null, null, null, new AppProperties.Mail(true, "email.send"), null, null, null));

    private static User user(long id, String username, String fullName, String email) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setFullName(fullName);
        u.setEmail(email);
        return u;
    }

    private final User asha = user(7, "asha", "Asha Shrestha", "asha@gmail.com");
    private final User ram = user(9, "ram", "Ram Thapa", "ram@gmail.com");

    private EmailMessage published() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(publisher).publish(captor.capture());
        return captor.getValue();
    }

    @Test
    void requestReceivedGoesToTheAddressee() {
        emails.requestReceived(asha, ram);

        EmailMessage m = published();
        assertThat(m.template()).isEqualTo("friend-request-received");
        assertThat(m.to()).isEqualTo("ram@gmail.com");
        assertThat(m.id()).isNotBlank();
        assertThat(m.createdAt()).isNotNull();
        assertThat(m.data()).isEqualTo(Map.of(
                "recipientName", "Ram Thapa",
                "actorId", "7",
                "actorName", "Asha Shrestha",
                "actorUsername", "asha",
                "actionUrl", "https://lunch.progress.com.np/friends",
                "appUrl", "https://lunch.progress.com.np"));
    }

    @Test
    void requestAcceptedGoesToTheRequester() {
        emails.requestAccepted(asha, ram);

        EmailMessage m = published();
        assertThat(m.template()).isEqualTo("friend-request-accepted");
        assertThat(m.to()).isEqualTo("asha@gmail.com");
        assertThat(m.data())
                .containsEntry("recipientName", "Asha Shrestha")
                .containsEntry("actorId", "9")
                .containsEntry("actorName", "Ram Thapa")
                .containsEntry("actorUsername", "ram");
    }
}
