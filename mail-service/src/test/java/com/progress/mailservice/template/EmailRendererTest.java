package com.progress.mailservice.template;

import com.progress.mailservice.InvalidMessageException;
import com.progress.mailservice.config.TemplateConfig;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmailRendererTest {

    private final EmailRenderer renderer = new EmailRenderer(new TemplateConfig().emailTemplateEngine());

    private static Map<String, String> friendData() {
        Map<String, String> d = new HashMap<>();
        d.put("recipientName", "Ram Thapa");
        d.put("actorId", "7");
        d.put("actorName", "Asha Shrestha");
        d.put("actorUsername", "asha");
        d.put("actionUrl", "https://lunch.progress.com.np/friends");
        d.put("appUrl", "https://lunch.progress.com.np");
        return d;
    }

    @Test
    void rendersFriendRequestReceived() {
        RenderedEmail email = renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, friendData());

        assertThat(email.subject()).isEqualTo("Asha Shrestha sent you a friend request");
        assertThat(email.html())
                .contains("Hi <span>Ram Thapa</span>,")
                .contains("<span>Asha Shrestha</span> sent you a friend request")
                .contains("@<span>asha</span> on LunchLedger")
                .contains("href=\"https://lunch.progress.com.np/friends\"")
                .contains(">Review request</a>")
                .contains("Asha Shrestha (@asha) wants to be friends on LunchLedger.")
                .contains("<title>Asha Shrestha sent you a friend request</title>")
                .contains(">lunch.progress.com.np</a>")
                // avatar disc: initials and the identity hue for id 7 (HUES[7])
                .contains(">AS</td>")
                .contains("background-color:#5F6B12")
                .doesNotContain(" th:", "xmlns:th");
        assertThat(email.text())
                .startsWith("Hi Ram Thapa,")
                .contains("Asha Shrestha (@asha) sent you a friend request on LunchLedger.")
                .contains("Review the request: https://lunch.progress.com.np/friends")
                .contains("LunchLedger · lunch.progress.com.np");
    }

    @Test
    void rendersFriendRequestAccepted() {
        Map<String, String> d = friendData();
        d.put("recipientName", "Asha Shrestha");
        d.put("actorName", "Ram Thapa");
        d.put("actorUsername", "ram");

        RenderedEmail email = renderer.render(EmailTemplate.FRIEND_REQUEST_ACCEPTED, d);

        assertThat(email.subject()).isEqualTo("Ram Thapa accepted your friend request");
        assertThat(email.html())
                .contains("<span>Ram Thapa</span> accepted your friend request")
                .contains("You and Ram Thapa are now friends on LunchLedger.")
                .contains(">Open Friends</a>")
                .contains(">RT</td>");
        assertThat(email.text())
                .contains("Ram Thapa (@ram) accepted your friend request on LunchLedger.")
                .contains("Open Friends: https://lunch.progress.com.np/friends");
    }

    private static Map<String, String> codeData() {
        Map<String, String> d = new HashMap<>();
        d.put("recipientName", "Asha Shrestha");
        d.put("code", "048291");
        d.put("expiresInMinutes", "10");
        d.put("expiresAt", "2026-12-04T06:10:00Z");
        d.put("appUrl", "https://lunch.progress.com.np");
        return d;
    }

    @Test
    void rendersEmailVerification() {
        RenderedEmail email = renderer.render(EmailTemplate.EMAIL_VERIFICATION, codeData());

        assertThat(email.subject()).isEqualTo("048291 is your LunchLedger verification code");
        assertThat(email.html())
                .contains("Hi <span>Asha Shrestha</span>,")
                .contains("Confirm your email to finish signing up")
                .contains(">048291</span>")
                .contains("It works for <span>10</span> minutes.")
                .contains("Enter 048291 to finish creating your LunchLedger account.")
                // no account exists yet, so the footer says why the email came
                .contains("this address was used to sign up for LunchLedger")
                .doesNotContain("activity on your LunchLedger account")
                .doesNotContain(" th:", "xmlns:th");
        assertThat(email.text())
                .startsWith("Hi Asha Shrestha,")
                .contains("    048291")
                .contains("It works for 10 minutes.")
                .contains("this address was used to sign up for LunchLedger");
    }

    @Test
    void rendersPasswordReset() {
        Map<String, String> d = codeData();
        d.put("username", "asha");

        RenderedEmail email = renderer.render(EmailTemplate.PASSWORD_RESET, d);

        assertThat(email.subject()).isEqualTo("048291 is your LunchLedger password reset code");
        assertThat(email.html())
                .contains("Reset your password")
                .contains("Your username is @<span>asha</span>")
                .contains(">048291</span>")
                .contains("Enter 048291 to set a new password for @asha.")
                .contains("activity on your LunchLedger account");
        assertThat(email.text())
                .contains("    048291")
                .contains("Your username is @asha.")
                .contains("your password stays as it is");
    }

    @Test
    void passwordResetNeedsTheUsername() {
        assertThatThrownBy(() -> renderer.render(EmailTemplate.PASSWORD_RESET, codeData()))
                .isInstanceOf(InvalidMessageException.class)
                .hasMessageContaining("username");
    }

    @Test
    void friendEmailsKeepTheUsualFooter() {
        assertThat(renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, friendData()).html())
                .contains("<span>You&#39;re getting this because of activity on your LunchLedger account.</span>");
    }

    @Test
    void escapesNamesInHtml() {
        Map<String, String> d = friendData();
        d.put("actorName", "<script>alert(1)</script> & Co");

        RenderedEmail email = renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, d);

        assertThat(email.html()).doesNotContain("<script>").contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; Co");
    }

    @Test
    void subjectIsOneLine() {
        Map<String, String> d = friendData();
        d.put("actorName", "Asha\r\nBcc: someone@example.com");

        assertThat(renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, d).subject())
                .isEqualTo("Asha Bcc: someone@example.com sent you a friend request");
    }

    @Test
    void refusesMissingValues() {
        Map<String, String> d = friendData();
        d.remove("actorName");
        d.put("actionUrl", " ");

        assertThatThrownBy(() -> renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, d))
                .isInstanceOf(InvalidMessageException.class)
                .hasMessageContaining("actorName")
                .hasMessageContaining("actionUrl");
    }

    @Test
    void refusesNonWebLinks() {
        Map<String, String> d = friendData();
        d.put("actionUrl", "javascript:alert(1)");

        assertThatThrownBy(() -> renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, d))
                .isInstanceOf(InvalidMessageException.class)
                .hasMessageContaining("actionUrl");
    }

    @Test
    void unknownTemplateIsInvalid() {
        assertThatThrownBy(() -> EmailTemplate.fromKey("weekly-digest"))
                .isInstanceOf(InvalidMessageException.class);
    }

    @Test
    void footerShowsTheAppsHostWithItsPort() {
        Map<String, String> d = friendData();
        d.put("appUrl", "http://localhost:4200");

        RenderedEmail email = renderer.render(EmailTemplate.FRIEND_REQUEST_RECEIVED, d);

        assertThat(email.html()).contains(">localhost:4200</a>");
        assertThat(email.text()).contains("LunchLedger · localhost:4200");
    }

    @Test
    void initialsFollowTheAppsRule() {
        assertThat(EmailRenderer.initials("Asha Shrestha")).isEqualTo("AS");
        assertThat(EmailRenderer.initials("Ram Bahadur Thapa")).isEqualTo("RT");
        assertThat(EmailRenderer.initials("progress")).isEqualTo("PR");
    }
}
