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

    private static Map<String, String> activityData(String change) {
        Map<String, String> d = new HashMap<>();
        d.put("recipientName", "Kapil Shrestha");
        d.put("actorId", "1");
        d.put("actorName", "Progress Maharjan");
        d.put("change", change);
        d.put("amount", "Rs. 110.00");
        d.put("balance", "Rs. 1,260.00");
        d.put("balanceKind", "owe");
        d.put("actionUrl", "https://lunch.progress.com.np/tabs/21");
        d.put("settingsUrl", "https://lunch.progress.com.np/profile");
        d.put("appUrl", "https://lunch.progress.com.np");
        return d;
    }

    private static Map<String, String> lunchData(String change) {
        Map<String, String> d = activityData(change);
        d.put("restaurant", "Himalayan Java");
        d.put("lunchDate", "Mon, 7 Dec 2026");
        return d;
    }

    @Test
    void rendersANewLunchWithPartOfTheShareTakenOver() {
        Map<String, String> d = lunchData("recorded");
        d.put("foodAmount", "Rs. 200.00");
        d.put("coveredBy", "Babita Rs. 90.00");
        d.put("coveredAmount", "Rs. 90.00");

        RenderedEmail email = renderer.render(EmailTemplate.LUNCH_ACTIVITY, d);

        assertThat(email.subject()).isEqualTo("Progress Maharjan recorded lunch at Himalayan Java: your part is Rs. 110.00");
        assertThat(email.html())
                .contains("<span>Progress Maharjan</span> recorded a lunch you were on")
                .contains("<span>Himalayan Java</span> · <span>Mon, 7 Dec 2026</span>")
                .contains(">Rs. 200.00</td>")
                .contains("Taken over by <span>Babita Rs. 90.00</span>")
                .contains(">Rs. 110.00</td>")
                .contains("In total you now owe <span>Progress Maharjan</span>")
                .contains(">Rs. 1,260.00</strong>")
                .contains("href=\"https://lunch.progress.com.np/tabs/21\"")
                .contains(">Open your tab</a>")
                .contains("href=\"https://lunch.progress.com.np/profile\"")
                .contains("You get this because Progress Maharjan keeps your lunch tab on LunchLedger.")
                .contains("Himalayan Java, Mon, 7 Dec 2026. Your part of this lunch: Rs. 110.00.")
                .contains(">PM</td>")
                .doesNotContain("You took over part of", "(was ", " th:", "xmlns:th");
        assertThat(email.text())
                .startsWith("Hi Kapil Shrestha,")
                .contains("Progress Maharjan recorded a lunch you were on: Himalayan Java, Mon, 7 Dec 2026.")
                .contains("Your food: Rs. 200.00")
                .contains("Taken over by Babita Rs. 90.00: -Rs. 90.00")
                .contains("Your part of this lunch: Rs. 110.00")
                .contains("In total you now owe Progress Maharjan Rs. 1,260.00.")
                .contains("Open your tab: https://lunch.progress.com.np/tabs/21")
                .contains("Turn these emails off in your profile: https://lunch.progress.com.np/profile")
                .doesNotContain("You took over", "[#", "[/]");
    }

    @Test
    void rendersALunchEditForSomeoneWhoTookOverAPart() {
        Map<String, String> d = lunchData("updated");
        d.put("amount", "Rs. 60.00");
        d.put("previousAmount", "Rs. 90.00");
        d.put("tookOverFrom", "Kapil Rs. 60.00");
        d.put("tookOverAmount", "Rs. 60.00");
        d.put("balanceKind", "credit");
        d.put("balance", "Rs. 40.00");

        RenderedEmail email = renderer.render(EmailTemplate.LUNCH_ACTIVITY, d);

        assertThat(email.subject()).isEqualTo("Progress Maharjan changed lunch at Himalayan Java: your part is now Rs. 60.00");
        assertThat(email.html())
                .contains("changed a lunch you were on")
                .contains("You took over part of <span>Kapil Rs. 60.00</span>")
                .contains("(was <span>Rs. 90.00</span>)")
                .contains("in credit with <span>Progress Maharjan</span>")
                .doesNotContain("Your food", "Taken over by");
        assertThat(email.text())
                .contains("You took over part of Kapil Rs. 60.00: +Rs. 60.00")
                .contains("Your part of this lunch: Rs. 60.00 (was Rs. 90.00)")
                .contains("You have Rs. 40.00 in credit with Progress Maharjan");
    }

    @Test
    void rendersBeingTakenOffALunch() {
        Map<String, String> d = lunchData("removed");
        d.put("amount", "Rs. 0.00");
        d.put("previousAmount", "Rs. 90.00");
        d.put("balanceKind", "settled");
        d.put("balance", "Rs. 0.00");

        RenderedEmail email = renderer.render(EmailTemplate.LUNCH_ACTIVITY, d);

        assertThat(email.subject()).isEqualTo("Progress Maharjan took you off lunch at Himalayan Java");
        assertThat(email.html())
                .contains("took you off a lunch")
                .contains("It was <span>Rs. 90.00</span>.")
                .contains("You are no longer on the Himalayan Java lunch of Mon, 7 Dec 2026.")
                .contains("all settled with <span>Progress Maharjan</span>")
                .doesNotContain("Your part of this lunch");
        assertThat(email.text())
                .contains("This lunch no longer counts toward what you owe. It was Rs. 90.00.")
                .doesNotContain("Your part of this lunch");
    }

    @Test
    void rendersAPayment() {
        Map<String, String> d = activityData("updated");
        d.put("amount", "Rs. 500.00");
        d.put("previousAmount", "Rs. 450.00");
        d.put("paidOn", "Sat, 5 Dec 2026");
        d.put("method", "bank transfer");

        RenderedEmail email = renderer.render(EmailTemplate.PAYMENT_ACTIVITY, d);

        assertThat(email.subject()).isEqualTo("Progress Maharjan changed your payment to Rs. 500.00");
        assertThat(email.html())
                .contains("changed a payment from you")
                .contains("<span>Sat, 5 Dec 2026</span> · <span>bank transfer</span>")
                .contains("(was <span>Rs. 450.00</span>)")
                .contains(">Rs. 500.00</td>");
        assertThat(email.text())
                .contains("Progress Maharjan changed a payment from you: Rs. 500.00 (was Rs. 450.00), Sat, 5 Dec 2026, bank transfer.");

        d.put("change", "recorded");
        d.remove("previousAmount");
        assertThat(renderer.render(EmailTemplate.PAYMENT_ACTIVITY, d).subject())
                .isEqualTo("Progress Maharjan recorded your payment of Rs. 500.00");
    }

    @Test
    void rendersAHandoverForTheGiverAndATaker() {
        Map<String, String> g = activityData("created");
        g.put("role", "giver");
        g.put("handedOn", "Sun, 6 Dec 2026");
        g.put("amount", "Rs. 90.00");
        g.put("takers", "Ram Rs. 50.00, Shyam Rs. 40.00");

        RenderedEmail giver = renderer.render(EmailTemplate.HANDOVER_ACTIVITY, g);
        assertThat(giver.subject()).isEqualTo("Progress Maharjan handed over Rs. 90.00 of your tab");
        assertThat(giver.html()).contains("<span>Ram Rs. 50.00, Shyam Rs. 40.00</span> now cover")
                .doesNotContain("Your part");
        assertThat(giver.text()).contains("Progress Maharjan handed over part of your tab: Ram Rs. 50.00, Shyam Rs. 40.00 now cover Rs. 90.00 of it.");

        Map<String, String> t = activityData("removed");
        t.put("role", "taker");
        t.put("handedOn", "Sun, 6 Dec 2026");
        t.put("amount", "Rs. 40.00");
        t.put("giverName", "Hari");

        RenderedEmail taker = renderer.render(EmailTemplate.HANDOVER_ACTIVITY, t);
        assertThat(taker.subject()).isEqualTo("You no longer cover Rs. 40.00 of Hari's tab");
        assertThat(taker.html()).contains("You no longer cover part of <span>Hari</span>'s tab")
                .contains("Taken off your tab");
        assertThat(taker.text()).contains("Progress Maharjan took Rs. 40.00 of Hari's tab off your tab.");
    }

    @Test
    void activityEmailsNeedTheBalance() {
        Map<String, String> d = lunchData("recorded");
        d.remove("balance");
        assertThatThrownBy(() -> renderer.render(EmailTemplate.LUNCH_ACTIVITY, d))
                .isInstanceOf(InvalidMessageException.class).hasMessageContaining("balance");
    }

    @Test
    void rendersGmailDisconnected() {
        Map<String, String> d = new HashMap<>();
        d.put("recipientName", "Asha Shrestha");
        d.put("gmailAddress", "asha.alerts@gmail.com");
        d.put("actionUrl", "https://lunch.progress.com.np/settings/payments");
        d.put("appUrl", "https://lunch.progress.com.np");

        RenderedEmail email = renderer.render(EmailTemplate.GMAIL_DISCONNECTED, d);

        assertThat(email.subject()).isEqualTo("Gmail payment checks have stopped");
        assertThat(email.html())
                .contains(">asha.alerts@gmail.com</p>")
                .contains(">Reconnect Gmail</a>")
                .doesNotContain("background-color:#5F6B12"); // no avatar: there's no other person here
        assertThat(email.text())
                .contains("Gmail payment checks have stopped for asha.alerts@gmail.com.")
                .contains("Reconnect Gmail: https://lunch.progress.com.np/settings/payments");
    }

    @Test
    void reviewSubjectCountsEmails() {
        Map<String, String> d = new HashMap<>();
        d.put("recipientName", "Asha Shrestha");
        d.put("count", "1");
        d.put("actionUrl", "https://lunch.progress.com.np/settings/payments");
        d.put("appUrl", "https://lunch.progress.com.np");

        assertThat(renderer.render(EmailTemplate.GMAIL_REVIEW_NEEDED, d).subject()).isEqualTo("1 payment email needs your review");

        d.put("count", "3");
        RenderedEmail email = renderer.render(EmailTemplate.GMAIL_REVIEW_NEEDED, d);
        assertThat(email.subject()).isEqualTo("3 payment emails need your review");
        assertThat(email.html()).contains(">3 payment emails need your review</p>").contains(">Review payments</a>");
        assertThat(email.text()).startsWith("Hi Asha Shrestha,").contains("3 payment emails need your review.");
    }
}
