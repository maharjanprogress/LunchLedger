package com.progress.lunchledger.gmail;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class GmailSyncQueryTest {

    private static final LinkedHashSet<String> SENDERS = new LinkedHashSet<>(List.of("txn@a.com.np", "alerts@b.com.np"));

    @Test
    void searchesOnlyConfiguredSendersSinceSetup() {
        Instant setup = Instant.parse("2026-12-10T00:00:00Z");

        assertThat(GmailSyncService.query(SENDERS, setup, null))
                .isEqualTo("from:(txn@a.com.np OR alerts@b.com.np) after:" + setup.getEpochSecond());
    }

    @Test
    void looksBackALittleBeforeTheLastSyncButNeverBeforeSetup() {
        Instant setup = Instant.parse("2026-12-10T00:00:00Z");
        Instant cursor = Instant.parse("2026-12-12T10:00:00Z");

        assertThat(GmailSyncService.query(SENDERS, setup, cursor))
                .endsWith("after:" + cursor.minus(Duration.ofHours(2)).getEpochSecond());
        assertThat(GmailSyncService.query(SENDERS, setup, setup.plusSeconds(60)))
                .endsWith("after:" + setup.getEpochSecond());
    }
}
