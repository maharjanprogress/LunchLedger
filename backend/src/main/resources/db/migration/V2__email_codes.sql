-- ---------------------------------------------------------------------------
-- One-time codes sent by email: sign-up verification and password reset.
-- Every account that exists has a verified email: new sign-ups are only created once their code is
-- entered, OAuth accounts come with a provider-verified address, and accounts from before this change
-- are treated as verified. So users needs no "verified" flag.
-- ---------------------------------------------------------------------------
CREATE TABLE email_codes (
    id            BIGSERIAL PRIMARY KEY,
    purpose       VARCHAR(20)  NOT NULL,
    -- Lower-cased address the code was sent to. Limits (resend wait, codes per hour) count by it.
    email         VARCHAR(255) NOT NULL,
    -- PASSWORD_RESET: the account being reset.
    user_id       BIGINT REFERENCES users (id) ON DELETE CASCADE,
    -- REGISTER: the sign-up waiting for its code. The password is already hashed.
    username      VARCHAR(40),
    full_name     VARCHAR(120),
    password_hash VARCHAR(255),
    -- HMAC of the code; the code itself is never stored.
    code_hash     VARCHAR(64)  NOT NULL,
    attempts      INT          NOT NULL DEFAULT 0,
    expires_at    TIMESTAMPTZ  NOT NULL,
    -- Set once the code is used, replaced by a newer one, or voided after too many wrong tries.
    closed_at     TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_email_code_purpose CHECK (purpose IN ('REGISTER', 'PASSWORD_RESET'))
);

CREATE INDEX ix_email_codes_email_created ON email_codes (email, created_at DESC);
CREATE INDEX ix_email_codes_user ON email_codes (user_id) WHERE user_id IS NOT NULL;

-- Bumped when the password changes; tokens carrying an older version stop working (signs out other devices).
ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;
