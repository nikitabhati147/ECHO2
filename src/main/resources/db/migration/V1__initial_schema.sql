-- Echo initial schema.
-- Rule: never edit a migration once it has run anywhere. Change the schema with a new V2__, V3__ ... file.

CREATE TABLE users (
    id              UUID                     PRIMARY KEY,
    email           VARCHAR(255)             NOT NULL,
    display_name    VARCHAR(80)              NOT NULL,
    password_hash   VARCHAR(100),            -- filled in once auth lands (Day 2)
    role            VARCHAR(20)              NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'))
);

-- Who can be "voiced" to. Curated directory: AI may suggest entries later, but a human verifies them.
CREATE TABLE authorities (
    id              UUID                     PRIMARY KEY,
    name            VARCHAR(160)             NOT NULL,
    email           VARCHAR(255)             NOT NULL,
    level           VARCHAR(20)              NOT NULL,
    category        VARCHAR(30),             -- NULL = handles every category
    locality        VARCHAR(120)             NOT NULL,
    verified        BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_authorities_level CHECK (level IN ('DIRECT', 'GOVERNMENT', 'NGO'))
);

CREATE TABLE problems (
    id              UUID                     PRIMARY KEY,
    author_id       UUID                     NOT NULL REFERENCES users (id),
    title           VARCHAR(140)             NOT NULL,
    description     VARCHAR(5000)            NOT NULL,
    category        VARCHAR(30)              NOT NULL,
    status          VARCHAR(20)              NOT NULL,
    locality        VARCHAR(120)             NOT NULL,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    voice_count     INTEGER                  NOT NULL DEFAULT 0,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT                   NOT NULL DEFAULT 0,  -- optimistic locking
    CONSTRAINT ck_problems_category CHECK (category IN
        ('ENVIRONMENT', 'INFRASTRUCTURE', 'EDUCATION', 'HEALTH', 'SAFETY', 'OTHER')),
    CONSTRAINT ck_problems_status CHECK (status IN
        ('OPEN', 'LEVEL_1', 'LEVEL_2', 'LEVEL_3', 'RESOLVED', 'CLOSED')),
    CONSTRAINT ck_problems_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_problems_longitude CHECK (longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_problems_voice_count CHECK (voice_count >= 0)
);

-- The feed's main query: newest problems, optionally narrowed by category / status / locality.
CREATE INDEX ix_problems_created_at ON problems (created_at DESC);
CREATE INDEX ix_problems_category_created_at ON problems (category, created_at DESC);
CREATE INDEX ix_problems_locality ON problems (locality);
CREATE INDEX ix_problems_author ON problems (author_id);

-- A "voice" is one user co-signing one problem. The unique constraint makes double-voicing impossible,
-- even under concurrent requests: the database is the final guard, not application code.
CREATE TABLE voices (
    id              UUID                     PRIMARY KEY,
    problem_id      UUID                     NOT NULL REFERENCES problems (id) ON DELETE CASCADE,
    user_id         UUID                     NOT NULL REFERENCES users (id),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_voices_problem_user UNIQUE (problem_id, user_id)
);

-- Append-only audit trail of every escalation step (Day 3 builds the engine that writes these).
CREATE TABLE escalation_events (
    id              UUID                     PRIMARY KEY,
    problem_id      UUID                     NOT NULL REFERENCES problems (id) ON DELETE CASCADE,
    authority_id    UUID                     REFERENCES authorities (id),
    from_status     VARCHAR(20)              NOT NULL,
    to_status       VARCHAR(20)              NOT NULL,
    note            VARCHAR(500),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX ix_escalation_events_problem ON escalation_events (problem_id, created_at);
