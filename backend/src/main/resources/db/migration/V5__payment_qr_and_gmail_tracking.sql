-- Payment QR codes and Gmail-based automatic payment tracking

-- ---------------------------------------------------------------------------
-- Payment QR codes: images live on disk (app.uploads.dir); this is their metadata.
-- ---------------------------------------------------------------------------
CREATE TABLE payment_qr_codes (
    id           BIGSERIAL PRIMARY KEY,
    owner_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    label        VARCHAR(60)  NOT NULL,
    details      VARCHAR(500),
    content_type VARCHAR(20)  NOT NULL,
    size_bytes   INTEGER      NOT NULL CHECK (size_bytes > 0),
    storage_key  VARCHAR(80)  NOT NULL UNIQUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_payment_qr_owner ON payment_qr_codes (owner_id);

-- ---------------------------------------------------------------------------
-- Payments: where each one came from. A payment made from a Gmail message carries that message's id,
-- and the unique index makes it impossible to record the same email twice.
-- ---------------------------------------------------------------------------
ALTER TABLE payments ADD COLUMN source VARCHAR(16) NOT NULL DEFAULT 'MANUAL';
ALTER TABLE payments ADD COLUMN gmail_message_id VARCHAR(64);

CREATE UNIQUE INDEX ux_payments_owner_gmail_message
    ON payments (owner_id, gmail_message_id) WHERE gmail_message_id IS NOT NULL;

-- ---------------------------------------------------------------------------
-- Gmail connection and monitoring settings: at most one per user.
-- ---------------------------------------------------------------------------
CREATE TABLE gmail_connections (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    -- DISCONNECTED, ACTIVE or NEEDS_RECONNECT
    status            VARCHAR(20)  NOT NULL,
    gmail_address     VARCHAR(255),
    -- AES-GCM encrypted (app.gmail.token-key); null whenever there is no usable grant
    refresh_token_enc TEXT,
    connected_at      TIMESTAMPTZ,
    interval_minutes  INTEGER      NOT NULL DEFAULT 15 CHECK (interval_minutes >= 15),
    -- Setup time: only emails received after this are read. Null until connected and configured.
    monitoring_since  TIMESTAMPTZ,
    -- The next sync searches from here (minus a small overlap)
    sync_cursor       TIMESTAMPTZ,
    next_sync_at      TIMESTAMPTZ,
    last_sync_at      TIMESTAMPTZ,
    last_success_at   TIMESTAMPTZ,
    last_error        VARCHAR(500),
    failure_count     INTEGER      NOT NULL DEFAULT 0,
    last_run_credited INTEGER,
    last_run_review   INTEGER,
    last_manual_sync_at TIMESTAMPTZ,
    -- Lease so that only one application instance syncs a connection at a time
    lease_owner       VARCHAR(80),
    lease_until       TIMESTAMPTZ,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_gmail_connections_due ON gmail_connections (next_sync_at) WHERE status = 'ACTIVE';

-- Words that introduce a username in a payment's remarks, e.g. "lunchledger ram".
CREATE TABLE gmail_keywords (
    connection_id BIGINT      NOT NULL REFERENCES gmail_connections (id) ON DELETE CASCADE,
    keyword       VARCHAR(20) NOT NULL,
    PRIMARY KEY (connection_id, keyword)
);

-- Alert senders to read (banks, wallets). Only mail from these addresses is ever looked at.
CREATE TABLE gmail_senders (
    id                BIGSERIAL PRIMARY KEY,
    connection_id     BIGINT       NOT NULL REFERENCES gmail_connections (id) ON DELETE CASCADE,
    address           VARCHAR(255) NOT NULL,
    method            VARCHAR(20)  NOT NULL,
    -- False for senders whose alerts never show the payer's remarks: their credits go to review.
    includes_remarks  BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ux_gmail_sender UNIQUE (connection_id, address)
);

-- ---------------------------------------------------------------------------
-- Every Gmail message looked at, so none is ever processed twice. Kept per user (not per connection)
-- so a disconnect and reconnect can't replay old messages.
-- ---------------------------------------------------------------------------
CREATE TABLE gmail_messages (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    gmail_message_id VARCHAR(64)    NOT NULL,
    received_at      TIMESTAMPTZ    NOT NULL,
    sender           VARCHAR(255),
    subject          VARCHAR(255),
    -- CREDITED (recorded automatically), REVIEW (waiting for the owner), RECORDED (recorded from review),
    -- DISMISSED, IGNORED (not a payment for us)
    outcome          VARCHAR(16)    NOT NULL,
    reason           VARCHAR(32),
    detail           VARCHAR(300),
    amount           NUMERIC(12, 2),
    username         VARCHAR(40),
    colleague_id     BIGINT REFERENCES colleagues (id) ON DELETE SET NULL,
    payment_id       BIGINT REFERENCES payments (id) ON DELETE SET NULL,
    method           VARCHAR(20),
    processed_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    resolved_at      TIMESTAMPTZ,
    CONSTRAINT ux_gmail_message UNIQUE (user_id, gmail_message_id)
);

CREATE INDEX ix_gmail_messages_outcome ON gmail_messages (user_id, outcome, received_at DESC);

-- ---------------------------------------------------------------------------
-- Pending Gmail authorizations (single use, short-lived). Shared by every application instance.
-- ---------------------------------------------------------------------------
CREATE TABLE gmail_oauth_states (
    state_hash    VARCHAR(64)  PRIMARY KEY,
    user_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- Hash of the random value in the browser cookie that started the flow
    browser_hash  VARCHAR(64)  NOT NULL,
    code_verifier VARCHAR(128) NOT NULL,
    expires_at    TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_gmail_oauth_states_expiry ON gmail_oauth_states (expires_at);
