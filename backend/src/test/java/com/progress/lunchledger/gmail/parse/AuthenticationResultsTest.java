package com.progress.lunchledger.gmail.parse;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationResultsTest {

    private static MessageHeader auth(String value) {
        return new MessageHeader("Authentication-Results", value);
    }

    @Test
    void dmarcPassForTheFromDomainVerifies() {
        List<MessageHeader> h = List.of(
                new MessageHeader("Delivered-To", "asha@gmail.com"),
                auth("mx.google.com;\r\n       dkim=pass header.i=@bank.com.np header.s=s1 header.b=abc;\r\n"
                        + "       spf=pass (google.com: domain of txn@bank.com.np designates 1.2.3.4 as permitted sender) smtp.mailfrom=txn@bank.com.np;\r\n"
                        + "       dmarc=pass (p=NONE sp=NONE dis=NONE) header.from=bank.com.np"));

        assertThat(AuthenticationResults.verifies(h, "bank.com.np")).isTrue();
    }

    @Test
    void alignedDkimAloneVerifies() {
        assertThat(AuthenticationResults.verifies(List.of(auth("mx.google.com; dkim=pass header.i=@bank.com.np header.s=s1")),
                "bank.com.np")).isTrue();
        // signed by the parent domain of a subdomain sender (relaxed alignment)
        assertThat(AuthenticationResults.verifies(List.of(auth("mx.google.com; dkim=pass header.d=bank.com.np")),
                "alerts.bank.com.np")).isTrue();
    }

    @Test
    void dkimFromAnotherDomainDoesNotVerify() {
        assertThat(AuthenticationResults.verifies(List.of(auth("mx.google.com; dkim=pass header.i=@mailer.example.com; spf=pass smtp.mailfrom=x@bank.com.np")),
                "bank.com.np")).isFalse();
        // a look-alike domain that merely ends with the same letters
        assertThat(AuthenticationResults.verifies(List.of(auth("mx.google.com; dkim=pass header.i=@evilbank.com.np")),
                "bank.com.np")).isFalse();
    }

    @Test
    void spfPassAloneDoesNotVerify() {
        assertThat(AuthenticationResults.verifies(List.of(auth("mx.google.com; spf=pass smtp.mailfrom=txn@bank.com.np; dkim=none; dmarc=fail header.from=bank.com.np")),
                "bank.com.np")).isFalse();
    }

    @Test
    void failuresDoNotVerify() {
        assertThat(AuthenticationResults.verifies(List.of(auth("mx.google.com; dkim=fail header.i=@bank.com.np; dmarc=fail header.from=bank.com.np")),
                "bank.com.np")).isFalse();
    }

    @Test
    void onlyTheTopmostHeaderCounts() {
        // The sender wrote a fake "pass" lower down; Gmail's own header on top says it failed.
        List<MessageHeader> h = List.of(
                auth("mx.google.com; dmarc=fail (p=REJECT) header.from=bank.com.np"),
                new MessageHeader("From", "Bank <txn@bank.com.np>"),
                auth("mx.google.com; dkim=pass header.i=@bank.com.np; dmarc=pass header.from=bank.com.np"));

        assertThat(AuthenticationResults.verifies(h, "bank.com.np")).isFalse();
    }

    @Test
    void headerFromAnotherServerIsNotTrusted() {
        assertThat(AuthenticationResults.verifies(List.of(auth("mail.attacker.example; dmarc=pass header.from=bank.com.np")),
                "bank.com.np")).isFalse();
    }

    @Test
    void noHeaderDoesNotVerify() {
        assertThat(AuthenticationResults.verifies(List.of(new MessageHeader("From", "txn@bank.com.np")), "bank.com.np")).isFalse();
        assertThat(AuthenticationResults.verifies(null, "bank.com.np")).isFalse();
    }
}
