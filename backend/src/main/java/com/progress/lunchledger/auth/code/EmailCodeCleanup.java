package com.progress.lunchledger.auth.code;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * Deletes old codes, with any sign-up details they hold. A day is longer than any code lives and than
 * the hourly send limit looks back, and it lets a sign-up ask for a new code for a while.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class EmailCodeCleanup {

    static final Duration KEEP_FOR = Duration.ofDays(1);

    private final EmailCodeRepository codes;
    private final Clock clock;

    @Scheduled(cron = "0 17 * * * *")
    @Transactional
    public void deleteOldCodes() {
        int deleted = codes.deleteCreatedBefore(Instant.now(clock).minus(KEEP_FOR));
        if (deleted > 0) {
            log.info("Deleted {} old email codes", deleted);
        }
    }
}
