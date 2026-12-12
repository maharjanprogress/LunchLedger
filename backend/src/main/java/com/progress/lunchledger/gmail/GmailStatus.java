package com.progress.lunchledger.gmail;

public enum GmailStatus {
    /** No Gmail grant stored. Settings may already exist. */
    DISCONNECTED,
    /** A working grant is stored. Monitoring runs once at least one sender is configured. */
    ACTIVE,
    /** Google rejected the stored grant (revoked, expired or scope removed). Needs the user to reconnect. */
    NEEDS_RECONNECT
}
