package com.progress.lunchledger.gmail;

/** The connection was disconnected while a sync was running: stop without recording anything more. */
class SyncStoppedException extends RuntimeException {
    SyncStoppedException() {
        super("Gmail was disconnected during the sync");
    }
}
