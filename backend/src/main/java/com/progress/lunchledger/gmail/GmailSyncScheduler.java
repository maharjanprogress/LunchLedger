package com.progress.lunchledger.gmail;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Every minute, syncs the connections that are due (each user picks 15 minutes or longer). Safe to run
 * on every instance: connections are leased in the database, so each is synced by one instance at a time.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.gmail", name = "scheduler-enabled", havingValue = "true", matchIfMissing = true)
class GmailSyncScheduler {

    private final GmailSyncService sync;
    private final GmailOAuthStateRepository states;

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT30S")
    public void tick() {
        try {
            sync.runDue();
        } catch (RuntimeException e) {
            log.error("Gmail sync tick failed", e);
        }
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    public void purgeExpiredAuthorizations() {
        states.deleteExpired(Instant.now());
    }
}
