-- ---------------------------------------------------------------------------
-- Tab handovers: colleagues taking responsibility for part of another colleague's balance
-- (e.g. two colleagues covering a guest's Rs 90 as 50 + 40). The handed-over total works like a
-- payment on the giver's ledger; each part is a dated charge on the taker's ledger that their own
-- payments settle oldest-first, alongside their lunches.
-- ---------------------------------------------------------------------------
CREATE TABLE handovers (
    id                BIGSERIAL PRIMARY KEY,
    owner_id          BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- Whose tab was handed over.
    from_colleague_id BIGINT      NOT NULL REFERENCES colleagues (id),
    handed_on         DATE        NOT NULL,
    note              VARCHAR(500),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_handovers_from ON handovers (from_colleague_id);
CREATE INDEX ix_handovers_owner_date ON handovers (owner_id, handed_on);

-- Who took how much. paid_amount/status are kept up to date the same way as lunch_shares.
CREATE TABLE handover_parts (
    id           BIGSERIAL PRIMARY KEY,
    handover_id  BIGINT         NOT NULL REFERENCES handovers (id) ON DELETE CASCADE,
    colleague_id BIGINT         NOT NULL REFERENCES colleagues (id),
    amount       NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    paid_amount  NUMERIC(12, 2) NOT NULL DEFAULT 0,
    status       VARCHAR(16)    NOT NULL,
    CONSTRAINT ux_handover_part UNIQUE (handover_id, colleague_id)
);

CREATE INDEX ix_handover_parts_colleague ON handover_parts (colleague_id);
