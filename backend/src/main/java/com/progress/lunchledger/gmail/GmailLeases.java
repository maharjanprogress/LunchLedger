package com.progress.lunchledger.gmail;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Sync bookkeeping in gmail_connections, written with single SQL statements so every application instance
 * agrees. A connection is synced only by the instance holding its lease; claims use
 * {@code FOR UPDATE SKIP LOCKED}, so two instances polling at once each get different connections, and
 * all times come from the database clock. A lease that outlives a crashed instance simply expires.
 */
@Component
@RequiredArgsConstructor
class GmailLeases {

    /** Identifies this application instance in lease_owner. */
    static final String INSTANCE = instanceName();

    private final JdbcTemplate jdbc;

    /** Leases up to {@code limit} connections that are due, and returns their ids. */
    List<Long> claimDue(int limit, Duration lease) {
        return jdbc.queryForList("""
                UPDATE gmail_connections SET lease_owner = ?, lease_until = now() + (? * interval '1 second')
                WHERE id IN (
                    SELECT c.id FROM gmail_connections c
                    WHERE c.status = 'ACTIVE' AND c.monitoring_since IS NOT NULL
                      AND c.next_sync_at IS NOT NULL AND c.next_sync_at <= now()
                      AND (c.lease_until IS NULL OR c.lease_until < now())
                      AND EXISTS (SELECT 1 FROM gmail_senders s WHERE s.connection_id = c.id)
                    ORDER BY c.next_sync_at
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED)
                RETURNING id
                """, Long.class, INSTANCE, lease.toSeconds(), limit);
    }

    /** Why a manual check couldn't start. */
    enum ManualClaim {CLAIMED, COOLDOWN, RUNNING, NOT_MONITORING}

    /**
     * Leases one connection for a check someone asked for. Shares one cooldown per connection, whoever
     * asks (owner or a payer), and never runs alongside another sync of the same connection.
     */
    ManualClaim claimManual(long connectionId, Duration lease, Duration cooldown) {
        int n = jdbc.update("""
                UPDATE gmail_connections
                SET lease_owner = ?, lease_until = now() + (? * interval '1 second'), last_manual_sync_at = now()
                WHERE id = ? AND status = 'ACTIVE' AND monitoring_since IS NOT NULL
                  AND (lease_until IS NULL OR lease_until < now())
                  AND (last_manual_sync_at IS NULL OR last_manual_sync_at <= now() - (? * interval '1 second'))
                  AND EXISTS (SELECT 1 FROM gmail_senders s WHERE s.connection_id = gmail_connections.id)
                """, INSTANCE, lease.toSeconds(), connectionId, cooldown.toSeconds());
        if (n == 1) {
            return ManualClaim.CLAIMED;
        }
        List<String> why = jdbc.queryForList("""
                SELECT CASE
                    WHEN status <> 'ACTIVE' OR monitoring_since IS NULL THEN 'NOT_MONITORING'
                    WHEN lease_until IS NOT NULL AND lease_until >= now() THEN 'RUNNING'
                    ELSE 'COOLDOWN' END
                FROM gmail_connections WHERE id = ?
                """, String.class, connectionId);
        return why.isEmpty() ? ManualClaim.NOT_MONITORING : ManualClaim.valueOf(why.get(0));
    }

    /** When the next manual check is allowed (null if now). */
    Instant manualAvailableAt(Instant lastManual, Duration cooldown) {
        if (lastManual == null) {
            return null;
        }
        Instant at = lastManual.plus(cooldown);
        return at.isAfter(Instant.now()) ? at : null;
    }

    /**
     * Records a finished sync and schedules the next one. {@code cursor} moves the search window forward;
     * null keeps it (the run didn't get through everything). Only applies if this instance still holds the
     * lease, so a disconnect during the run isn't undone.
     */
    boolean finishSuccess(long id, Instant cursor, int credited, int review) {
        return jdbc.update("""
                UPDATE gmail_connections
                SET lease_owner = NULL, lease_until = NULL, last_sync_at = now(), last_success_at = now(),
                    last_error = NULL, failure_count = 0, last_run_credited = ?, last_run_review = ?,
                    sync_cursor = COALESCE(CAST(? AS timestamptz), sync_cursor),
                    next_sync_at = now() + (interval_minutes * interval '1 minute'), updated_at = now()
                WHERE id = ? AND lease_owner = ?
                """, credited, review, cursor == null ? null : Timestamp.from(cursor), id, INSTANCE) == 1;
    }

    /** A temporary failure: keep everything, try again at the next interval. */
    void finishFailure(long id, String error) {
        jdbc.update("""
                UPDATE gmail_connections
                SET lease_owner = NULL, lease_until = NULL, last_sync_at = now(), last_error = ?,
                    failure_count = failure_count + 1,
                    next_sync_at = now() + (interval_minutes * interval '1 minute'), updated_at = now()
                WHERE id = ? AND lease_owner = ?
                """, truncate(error), id, INSTANCE);
    }

    /**
     * Google no longer accepts the grant. Drops the token and stops scheduling, but keeps the setup time and
     * cursor so reconnecting catches up. Compare-and-set on the token: if the user reconnected meanwhile,
     * the new grant is left alone. Returns true only for the call that made the change (one email).
     */
    boolean markNeedsReconnect(long id, String tokenUsed, String error) {
        return jdbc.update("""
                UPDATE gmail_connections
                SET status = 'NEEDS_RECONNECT', refresh_token_enc = NULL, next_sync_at = NULL,
                    lease_owner = NULL, lease_until = NULL, last_sync_at = now(), last_error = ?,
                    failure_count = failure_count + 1, updated_at = now()
                WHERE id = ? AND status = 'ACTIVE' AND refresh_token_enc = ?
                """, truncate(error), id, tokenUsed) == 1;
    }

    void release(long id) {
        jdbc.update("UPDATE gmail_connections SET lease_owner = NULL, lease_until = NULL WHERE id = ? AND lease_owner = ?",
                id, INSTANCE);
    }

    /** Used by disconnect: whatever is running loses its lease. */
    void clear(long id) {
        jdbc.update("UPDATE gmail_connections SET lease_owner = NULL, lease_until = NULL WHERE id = ?", id);
    }

    private static String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() <= 500 ? s : s.substring(0, 500);
    }

    private static String instanceName() {
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        } catch (Exception e) {
            host = "instance";
        }
        String name = host + "-" + UUID.randomUUID().toString().substring(0, 8);
        return name.length() <= 80 ? name : name.substring(name.length() - 80);
    }
}
