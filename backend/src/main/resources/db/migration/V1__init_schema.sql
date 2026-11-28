-- LunchLedger initial schema

-- ---------------------------------------------------------------------------
-- Users & roles
-- ---------------------------------------------------------------------------
CREATE TABLE roles (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(32) NOT NULL UNIQUE
);

INSERT INTO roles (name) VALUES ('CLIENT');

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(40)  NOT NULL,
    email         VARCHAR(255) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    password_hash VARCHAR(255),
    avatar_url    VARCHAR(1024),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX ux_users_username ON users (lower(username));
CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

CREATE TABLE user_roles (
    user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles (id),
    PRIMARY KEY (user_id, role_id)
);

-- A user may sign in with several OAuth providers (Google, GitHub).
CREATE TABLE user_identities (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider         VARCHAR(20)  NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_identity_provider_user UNIQUE (provider, provider_user_id)
);

-- ---------------------------------------------------------------------------
-- Friendships
-- ---------------------------------------------------------------------------
CREATE TABLE friendships (
    id           BIGSERIAL PRIMARY KEY,
    requester_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    addressee_id BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status       VARCHAR(16) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    responded_at TIMESTAMPTZ,
    CONSTRAINT ck_friendship_not_self CHECK (requester_id <> addressee_id)
);

-- One friendship row per unordered pair of users.
CREATE UNIQUE INDEX ux_friendship_pair
    ON friendships (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id));

-- ---------------------------------------------------------------------------
-- Colleagues (people the owner buys lunch for; "self" is the owner themself)
-- ---------------------------------------------------------------------------
CREATE TABLE colleagues (
    id             BIGSERIAL PRIMARY KEY,
    owner_id       BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name           VARCHAR(120) NOT NULL,
    notes          VARCHAR(1000),
    regular        BOOLEAN      NOT NULL DEFAULT FALSE,
    is_self        BOOLEAN      NOT NULL DEFAULT FALSE,
    archived       BOOLEAN      NOT NULL DEFAULT FALSE,
    linked_user_id BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_colleagues_owner ON colleagues (owner_id);
CREATE INDEX ix_colleagues_linked_user ON colleagues (linked_user_id);
-- A friend can be linked to at most one colleague entry of a given owner.
CREATE UNIQUE INDEX ux_colleague_owner_linked ON colleagues (owner_id, linked_user_id) WHERE linked_user_id IS NOT NULL;
-- Exactly one "Me" entry per owner.
CREATE UNIQUE INDEX ux_colleague_owner_self ON colleagues (owner_id) WHERE is_self;

-- ---------------------------------------------------------------------------
-- Restaurants & menu
-- ---------------------------------------------------------------------------
CREATE TABLE restaurants (
    id         BIGSERIAL PRIMARY KEY,
    owner_id   BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    name       VARCHAR(120) NOT NULL,
    location   VARCHAR(255),
    phone      VARCHAR(40),
    notes      VARCHAR(1000),
    archived   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX ix_restaurants_owner ON restaurants (owner_id);

CREATE TABLE food_items (
    id            BIGSERIAL PRIMARY KEY,
    restaurant_id BIGINT         NOT NULL REFERENCES restaurants (id) ON DELETE CASCADE,
    name          VARCHAR(120)   NOT NULL,
    price         NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    archived      BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX ix_food_items_restaurant ON food_items (restaurant_id);

-- ---------------------------------------------------------------------------
-- Lunches
-- ---------------------------------------------------------------------------
CREATE TABLE lunches (
    id            BIGSERIAL PRIMARY KEY,
    owner_id      BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    restaurant_id BIGINT      NOT NULL REFERENCES restaurants (id),
    lunch_date    DATE        NOT NULL,
    note          VARCHAR(500),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_lunches_owner_date ON lunches (owner_id, lunch_date);

-- Each line snapshots the item name and price at the time of the lunch.
CREATE TABLE lunch_items (
    id           BIGSERIAL PRIMARY KEY,
    lunch_id     BIGINT         NOT NULL REFERENCES lunches (id) ON DELETE CASCADE,
    colleague_id BIGINT         NOT NULL REFERENCES colleagues (id),
    food_item_id BIGINT REFERENCES food_items (id) ON DELETE SET NULL,
    item_name    VARCHAR(120)   NOT NULL,
    unit_price   NUMERIC(12, 2) NOT NULL CHECK (unit_price >= 0),
    quantity     INTEGER        NOT NULL CHECK (quantity > 0),
    line_total   NUMERIC(12, 2) NOT NULL
);

CREATE INDEX ix_lunch_items_lunch ON lunch_items (lunch_id);
CREATE INDEX ix_lunch_items_colleague ON lunch_items (colleague_id);

-- What each participant owes for a lunch, and how much of it payments have covered (FIFO).
CREATE TABLE lunch_shares (
    id           BIGSERIAL PRIMARY KEY,
    lunch_id     BIGINT         NOT NULL REFERENCES lunches (id) ON DELETE CASCADE,
    colleague_id BIGINT         NOT NULL REFERENCES colleagues (id),
    amount       NUMERIC(12, 2) NOT NULL,
    paid_amount  NUMERIC(12, 2) NOT NULL DEFAULT 0,
    status       VARCHAR(16)    NOT NULL,
    CONSTRAINT ux_lunch_share UNIQUE (lunch_id, colleague_id)
);

CREATE INDEX ix_lunch_shares_colleague ON lunch_shares (colleague_id);

-- ---------------------------------------------------------------------------
-- Payments received from colleagues
-- ---------------------------------------------------------------------------
CREATE TABLE payments (
    id           BIGSERIAL PRIMARY KEY,
    owner_id     BIGINT         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    colleague_id BIGINT         NOT NULL REFERENCES colleagues (id),
    amount       NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
    paid_on      DATE           NOT NULL,
    method       VARCHAR(20)    NOT NULL,
    note         VARCHAR(500),
    created_at   TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX ix_payments_colleague ON payments (colleague_id);
CREATE INDEX ix_payments_owner_date ON payments (owner_id, paid_on);
