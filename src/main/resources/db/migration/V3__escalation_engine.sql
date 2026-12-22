-- NULL locality = this authority covers every place (used as a fallback).
ALTER TABLE authorities ALTER COLUMN locality DROP NOT NULL;

-- Who is handling the problem now, and until when.
ALTER TABLE problems ADD COLUMN current_authority_id UUID REFERENCES authorities (id);
ALTER TABLE problems ADD COLUMN respond_by TIMESTAMP WITH TIME ZONE;       -- NULL = no deadline running
ALTER TABLE problems ADD COLUMN acknowledged_at TIMESTAMP WITH TIME ZONE;
-- Only a hash of the emailed link's token is stored on the problem, like a password.
ALTER TABLE problems ADD COLUMN response_token_hash VARCHAR(64);
-- Deliberately not UNIQUE. PostgreSQL takes a stronger row lock when an UPDATE changes a unique column,
-- which could deadlock with other people voicing at that moment. 256 random bits never collide anyway.
CREATE INDEX ix_problems_response_token ON problems (response_token_hash);
CREATE INDEX ix_problems_respond_by ON problems (respond_by);

-- Transactional outbox: the email is saved in the same transaction as the escalation, then sent later.
CREATE TABLE outbox_emails (
    id              UUID                     PRIMARY KEY,
    recipient       VARCHAR(255)             NOT NULL,
    subject         VARCHAR(255)             NOT NULL,
    body            VARCHAR(10000),          -- wiped after real sending, because it holds the reply link
    status          VARCHAR(20)              NOT NULL,
    attempts        INTEGER                  NOT NULL,
    next_attempt_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_error      VARCHAR(500),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    sent_at         TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_outbox_status CHECK (status IN ('PENDING', 'SENT', 'FAILED'))
);
CREATE INDEX ix_outbox_due ON outbox_emails (status, next_attempt_at);
